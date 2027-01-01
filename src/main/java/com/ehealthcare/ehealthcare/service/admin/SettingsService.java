package com.ehealthcare.ehealthcare.service.admin;

import com.ehealthcare.ehealthcare.entity.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

import static com.ehealthcare.ehealthcare.common.AppConstants.*;
import static com.ehealthcare.ehealthcare.service.admin.AdminForms.*;
import static com.ehealthcare.ehealthcare.service.admin.AdminRule.require;

@Service
@Validated
@RequiredArgsConstructor
@Transactional(isolation = Isolation.SERIALIZABLE)
public class SettingsService {
    private final ScheduleStore schedule;
    private final EntityManager em;
    private final AdminAudit audit;
    private final JsonMapper json;
    private final ScheduleUpdates updates;

    // Dấu phiên bản để phát hiện hai người cùng sửa cả bảng trên M12.
    @Transactional(readOnly = true)
    public String revision(List<CaTruc> shifts, List<LoaiBaoHiem> plans) {
        var values = new TreeMap<String, String>();
        shifts.forEach(c -> values.put("ca:" + c.getMaCaTruc(), snapshot(c, List.of())));
        plans.forEach(p -> values.put("bh:" + p.getMaLoaiBH(), snapshot(p)));
        return UUID.nameUUIDFromBytes(json.writeValueAsBytes(values)).toString();
    }

    public void save(@Valid Configuration form, String employee) {
        List<CaTruc> active = schedule.lockShifts();
        var plans = em.createQuery("from LoaiBaoHiem order by maLoaiBH", LoaiBaoHiem.class)
                .setLockMode(LockModeType.PESSIMISTIC_WRITE).getResultList();
        require(revision(active, plans).equals(form.revision()), "Cấu hình đã thay đổi. Hãy tải lại trang.");
        var editable = plans.stream().filter(p -> !MA_BH_KHONG_BAO_HIEM.equalsIgnoreCase(p.getMaLoaiBH().strip()))
                .collect(Collectors.toMap(LoaiBaoHiem::getMaLoaiBH, p -> p));
        for (Insurance row : form.plans()) {
            var plan = editable.remove(row.id());
            require(plan != null, "E4a · Gói KBH chỉ được đọc. Kiểm tra mã bảo hiểm và gói bị lặp.");
            updatePlan(plan, row, employee);
        }
        require(editable.isEmpty(), "Thiếu gói bảo hiểm. Hãy tải lại cấu hình.");
        applyShifts(active, form.shifts(), form.removed(), form.confirmMove(), employee);
    }

    // Giữ hai đường dẫn lưu từng dòng của bản TV4 trước.
    public void insurance(@Valid Insurance form, String employee) {
        var plan = em.find(LoaiBaoHiem.class, form.id(), LockModeType.PESSIMISTIC_WRITE);
        require(plan != null, "Không tìm thấy gói bảo hiểm.");
        require(!MA_BH_KHONG_BAO_HIEM.equalsIgnoreCase(plan.getMaLoaiBH().strip()), "E4a · Gói KBH chỉ được đọc.");
        updatePlan(plan, form, employee);
    }

    private void updatePlan(LoaiBaoHiem plan, Insurance row, String employee) {
        if (plan.getPhiHangThang().compareTo(row.fee()) == 0 && plan.getTyLeChiTra().compareTo(row.percent()) == 0
                && plan.getMucToiDa().compareTo(row.cap()) == 0) return;
        String before = snapshot(plan);
        plan.setPhiHangThang(row.fee());
        plan.setTyLeChiTra(row.percent());
        plan.setMucToiDa(row.cap());
        audit.log(employee, LOG_CAU_HINH_HE_THONG, OBJ_LOAI_BAO_HIEM, plan.getMaLoaiBH(), before, snapshot(plan));
    }

    public void shift(@Valid Shift form, String employee) {
        List<CaTruc> active = schedule.lockShifts();
        require(active.stream().anyMatch(c -> c.getMaCaTruc().equals(form.id())), "Ca đã thay đổi. Hãy tải lại cấu hình.");
        var rows = active.stream().map(c -> c.getMaCaTruc().equals(form.id())
                ? new ShiftRow(form.id(), c.getTenCaTruc(), form.start(), form.end())
                : new ShiftRow(c.getMaCaTruc(), c.getTenCaTruc(), c.getGioBatDau(), c.getGioKetThuc())).toList();
        applyShifts(active, rows, List.of(), Boolean.TRUE.equals(form.confirmMove()), employee);
    }

    private void applyShifts(List<CaTruc> active, List<ShiftRow> rows, List<String> removed,
                             boolean confirmMove, String employee) {
        LocalDateTime now = LocalDateTime.now();
        validateTimes(rows, now);
        var existing = active.stream().collect(Collectors.toMap(CaTruc::getMaCaTruc, c -> c));
        int next = active.stream().mapToInt(CaTruc::getThuTu).max().orElse(0);
        boolean changed = false;
        for (String id : removed) {
            CaTruc old = existing.remove(id);
            checkEditable(old, now);
            require(future(old, now).isEmpty(), "Hãy đổi lịch tương lai của " + old.getTenCaTruc() + " trước khi xóa.");
            String before = snapshot(old, List.of());
            old.setTrangThai(CA_NGUNG_AP_DUNG);
            audit.log(employee, LOG_CAU_HINH_HE_THONG, OBJ_CA_TRUC, id, before, snapshot(old, List.of()));
            changed = true;
        }
        for (ShiftRow row : rows) {
            if (row.id() == null) {
                CaTruc added = create(row, ++next);
                audit.log(employee, LOG_CAU_HINH_HE_THONG, OBJ_CA_TRUC, added.getMaCaTruc(), null, snapshot(added, List.of()));
            } else {
                CaTruc old = existing.remove(row.id());
                require(old != null, "Mã ca bị lặp hoặc không còn áp dụng.");
                boolean retimed = !row.start().equals(old.getGioBatDau()) || !row.end().equals(old.getGioKetThuc());
                if (!retimed && row.name().strip().equals(old.getTenCaTruc())) continue;
                checkEditable(old, now);
                updateShift(old, row, retimed, confirmMove, now, employee);
            }
            changed = true;
        }
        require(existing.isEmpty(), "Thiếu ca trực. Hãy tải lại cấu hình.");
        if (changed) updates.changed();
    }

    private void validateTimes(List<ShiftRow> rows, LocalDateTime now) {
        require(!rows.isEmpty(), "Phải giữ ít nhất một ca.");
        // Sắp theo giờ bắt đầu, so cả cặp cuối ngày và đầu ngày hôm sau.
        var sorted = rows.stream().sorted(Comparator.comparing(ShiftRow::start)).toList();
        for (int i = 0; i < sorted.size(); i++) {
            var row = sorted.get(i);
            require(!row.start().equals(row.end()) && row.start().getSecond()==0 && row.end().getSecond()==0
                    && row.start().getNano()==0 && row.end().getNano()==0, "Nhập hai mốc giờ khác nhau theo giờ và phút.");
            var interval = DutyTimes.on(now.toLocalDate(), row.start(), row.end());
            boolean last = i + 1 == sorted.size();
            var next = sorted.get(last ? 0 : i + 1);
            require(!interval.end().isAfter(now.toLocalDate().plusDays(last ? 1 : 0).atTime(next.start())),
                    "Giờ trùng nhau giữa " + row.name() + " và " + next.name() + ".");
        }
    }

    private void checkEditable(CaTruc old, LocalDateTime now) {
        require(old != null, "Ca không còn áp dụng.");
        require(!DutyTimes.active(old, now), "Không thể sửa hoặc xóa ca đang chạy.");
        require(!schedule.waiting(old), "Ca còn lượt chờ khám hoặc đang khám.");
    }

    private List<LichTruc> future(CaTruc old, LocalDateTime now) {
        return schedule.futureOrToday(old, now.toLocalDate()).stream()
                .filter(l -> now.isBefore(DutyTimes.of(l).start())).toList();
    }

    private CaTruc create(ShiftRow row, int order) {
        var shift = CaTruc.builder().maCaTruc("CA" + UUID.randomUUID().toString().substring(0,8).toUpperCase())
                .tenCaTruc(row.name().strip()).thuTu(order).trangThai(CA_DANG_AP_DUNG)
                .gioBatDau(row.start()).gioKetThuc(row.end()).build();
        em.persist(shift);
        return shift;
    }

    private void updateShift(CaTruc old, ShiftRow row, boolean retimed, boolean confirmMove,
                             LocalDateTime now, String employee) {
        String before = snapshot(old, List.of());
        CaTruc target = old;
        List<LichTruc> moved = List.of();
        if (retimed && schedule.referenced(old)) {
            moved = future(old, now);
            for (LichTruc duty : moved) {
                require(!schedule.registered(duty), "Lịch tương lai đã có lượt đăng ký, không thể chuyển ca.");
                require(now.isBefore(duty.getNgayTruc().atTime(row.start())), "Giờ mới làm lịch tương lai bắt đầu trong quá khứ.");
            }
            require(moved.isEmpty() || confirmMove,
                    "Cần xác nhận chuyển " + moved.size() + " lịch tương lai chưa có lượt đăng ký.");
            old.setTrangThai(CA_NGUNG_AP_DUNG);
            target = create(row, old.getThuTu());
            for (LichTruc duty : moved) duty.setCaTruc(target);
        } else {
            old.setTenCaTruc(row.name().strip());
            old.setGioBatDau(row.start());
            old.setGioKetThuc(row.end());
        }
        audit.log(employee, LOG_CAU_HINH_HE_THONG, OBJ_CA_TRUC, row.id(), before,
                snapshot(target, moved.stream().map(LichTruc::getMaLichTruc).toList()));
    }

    private String snapshot(CaTruc c, List<Integer> moved) {
        return json.writeValueAsString(Map.of("maCaTruc", c.getMaCaTruc(), "tenCaTruc", c.getTenCaTruc(),
                "gioBatDau", c.getGioBatDau().toString(), "gioKetThuc", c.getGioKetThuc().toString(),
                "thuTu", c.getThuTu(), "trangThai", c.getTrangThai(), "lichChuyen", moved));
    }

    private String snapshot(LoaiBaoHiem plan) {
        return json.writeValueAsString(Map.of("maLoaiBH", plan.getMaLoaiBH(), "tenLoaiBH", plan.getTenLoaiBH(),
                "phiHangThang", plan.getPhiHangThang(), "tyLeChiTra", plan.getTyLeChiTra(), "mucToiDa", plan.getMucToiDa()));
    }
}
