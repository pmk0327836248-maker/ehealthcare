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

import java.time.LocalDateTime;

import static com.ehealthcare.ehealthcare.common.AppConstants.*;
import static com.ehealthcare.ehealthcare.service.admin.AdminRule.require;

@Service
@Validated
@RequiredArgsConstructor
@Transactional(isolation = Isolation.SERIALIZABLE)
public class DoctorService {
    private final ScheduleStore schedule;
    private final EntityManager em;
    private final ScheduleUpdates updates;

    public void save(@Valid AdminForms.Doctor form, boolean create) {
        schedule.lockShifts();
        BacSi doctor = em.find(BacSi.class, form.id(), LockModeType.PESSIMISTIC_WRITE);
        require(create == (doctor == null), create ? "Mã bác sĩ đã tồn tại." : "Không tìm thấy bác sĩ.");
        ChuyenKhoa specialty = em.find(ChuyenKhoa.class, form.specialty());
        require(specialty != null && DM_DANG_SU_DUNG.equals(specialty.getTrangThai()),
                "Chọn chuyên khoa đang sử dụng.");
        if (create) {
            doctor = BacSi.builder().maBacSi(form.id()).trangThai(BS_DANG_LAM_VIEC).build();
        } else if (!doctor.getChuyenKhoa().getMaChuyenKhoa().equals(form.specialty())) {
            require(!schedule.unfinished(doctor, null, LocalDateTime.now()),
                    "Hãy xử lý hết lịch chưa kết thúc trước khi chuyển khoa.");
        }
        doctor.setHoTen(form.name().strip());
        doctor.setTrinhDo(form.degree().strip());
        doctor.setChuyenKhoa(specialty);
        setWorking(doctor, form.working());
        doctor.setPhongMacDinh(form.room());
        doctor.setSoDienThoai(form.phone());
        doctor.setEmailNoiBo(form.email());
        doctor.setGhiChuChuyenMon(form.notes());
        if (create) em.persist(doctor);
        updates.changed();
    }

    public void setWorking(String id, boolean active) {
        schedule.lockShifts();
        BacSi doctor = em.find(BacSi.class, id, LockModeType.PESSIMISTIC_WRITE);
        require(doctor != null, "Không tìm thấy bác sĩ.");
        setWorking(doctor, active);
        updates.changed();
    }

    private void setWorking(BacSi doctor, boolean active) {
        if (active) {
            require(DM_DANG_SU_DUNG.equals(doctor.getChuyenKhoa().getTrangThai()),
                    "Cần mở lại chuyên khoa hoặc chuyển khoa trước khi cho bác sĩ làm việc.");
        } else if (em.contains(doctor)) {
            require(!schedule.unfinished(doctor, null, LocalDateTime.now()),
                    "Bác sĩ còn lịch chưa kết thúc. Hãy đổi lịch trước khi tạm nghỉ.");
        }
        doctor.setTrangThai(active ? BS_DANG_LAM_VIEC : BS_TAM_NGHI);
    }

    public void assign(@Valid AdminForms.Duty form) {
        var shifts = schedule.lockShifts();
        LichTruc duty = form.id() == null ? new LichTruc()
                : em.find(LichTruc.class, form.id(), LockModeType.PESSIMISTIC_WRITE);
        LocalDateTime now = LocalDateTime.now();
        require(duty != null, "Lịch trực không còn tồn tại.");
        if (form.id() != null) {
            require(now.isBefore(DutyTimes.of(duty).start()) && !schedule.registered(duty),
                    "E5d · Không đổi lịch đã bắt đầu hoặc đã có lượt đăng ký.");
        }
        CaTruc shift = shifts.stream().filter(c -> c.getMaCaTruc().equals(form.shift())).findFirst()
                .orElseThrow(() -> new AdminRule("E5b · Ca trực không còn áp dụng."));
        require(now.isBefore(form.day().atTime(shift.getGioBatDau())),
                "E5d · Chọn ca chưa bắt đầu.");
        BacSi doctor = em.find(BacSi.class, form.doctor());
        require(doctor != null && BS_DANG_LAM_VIEC.equals(doctor.getTrangThai())
                && DM_DANG_SU_DUNG.equals(doctor.getChuyenKhoa().getTrangThai()),
                "E5c · Bác sĩ đang nghỉ hoặc chuyên khoa đã ngừng sử dụng.");
        for (LichTruc other : schedule.on(form.day())) {
            if (other.getMaLichTruc().equals(form.id()) || !other.getCaTruc().getMaCaTruc().equals(form.shift())) continue;
            require(!other.getBacSi().getMaBacSi().equals(form.doctor()), "5a · Bác sĩ đã được phân công trong ca.");
            require(!other.getMaPhongKham().equalsIgnoreCase(form.room()), "5a · Phòng đã được sử dụng trong ca.");
        }
        duty.setNgayTruc(form.day());
        duty.setCaTruc(shift);
        duty.setBacSi(doctor);
        duty.setMaPhongKham(form.room());
        if (form.id() == null) em.persist(duty);
        updates.changed();
    }
}
