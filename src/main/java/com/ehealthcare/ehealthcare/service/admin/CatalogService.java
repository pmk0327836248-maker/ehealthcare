package com.ehealthcare.ehealthcare.service.admin;

import com.ehealthcare.ehealthcare.entity.ChuyenKhoa;
import com.ehealthcare.ehealthcare.entity.Thuoc;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.Map;
import static com.ehealthcare.ehealthcare.common.AppConstants.*;
import static com.ehealthcare.ehealthcare.service.admin.AdminRule.require;

@Service
@Validated
@Transactional
@RequiredArgsConstructor
public class CatalogService {
    private final EntityManager em;
    private final ScheduleUpdates updates;
    private final ScheduleStore schedule;
    private final AdminAudit audit;
    private final JsonMapper json;

    public void saveSpecialty(@Valid AdminForms.Specialty form, boolean create, String employee) {
        ChuyenKhoa item = em.find(ChuyenKhoa.class, form.id(), LockModeType.PESSIMISTIC_WRITE);
        require(create == (item == null), create ? "Mã chuyên khoa đã tồn tại." : "Không tìm thấy chuyên khoa.");
        String before = create ? null : snapshot(item);
        if (create) item = ChuyenKhoa.builder().maChuyenKhoa(form.id()).trangThai(DM_DANG_SU_DUNG).build();
        item.setTenChuyenKhoa(form.name().strip());
        item.setDonGiaKham(form.price());
        if (create) em.persist(item);
        audit.log(employee, LOG_CAP_NHAT_DANH_MUC, OBJ_CHUYEN_KHOA, form.id(), before, snapshot(item));
        updates.changed();
    }

    public void setSpecialtyActive(String id, boolean active, String employee) {
        schedule.lockShifts();
        ChuyenKhoa item = em.find(ChuyenKhoa.class, id, LockModeType.PESSIMISTIC_WRITE);
        require(item != null, "Không tìm thấy chuyên khoa.");
        if (!active) require(!schedule.unfinished(null, item, LocalDateTime.now()),
                "Chuyên khoa còn lịch chưa kết thúc. Hãy xử lý lịch trước khi ngừng.");
        String before = snapshot(item);
        item.setTrangThai(active ? DM_DANG_SU_DUNG : DM_NGUNG_SU_DUNG);
        audit.log(employee, LOG_DOI_TRANG_THAI_DM, OBJ_CHUYEN_KHOA, id, before, snapshot(item));
        updates.changed();
    }

    public void saveMedicine(@Valid AdminForms.Medicine form, boolean create, String employee) {
        Thuoc item = em.find(Thuoc.class, form.id(), LockModeType.PESSIMISTIC_WRITE);
        require(create == (item == null), create ? "Mã thuốc đã tồn tại." : "Không tìm thấy thuốc.");
        String before = create ? null : snapshot(item);
        require(create || form.initialStock() == null, "Dùng chức năng Nhập kho để tăng tồn kho.");
        if (create) item = Thuoc.builder().maThuoc(form.id()).trangThai(DM_DANG_SU_DUNG)
                .soLuongTon(form.initialStock() == null ? 0 : form.initialStock()).build();
        item.setTenThuoc(form.name().strip());
        item.setDonViTinh(form.unit().strip());
        item.setDonGia(form.price());
        if (create) em.persist(item);
        audit.log(employee, LOG_CAP_NHAT_DANH_MUC, OBJ_THUOC, form.id(), before, snapshot(item));
    }

    public void setMedicineActive(String id, boolean active, String employee) {
        Thuoc item = medicine(id);
        String before = snapshot(item);
        item.setTrangThai(active ? DM_DANG_SU_DUNG : DM_NGUNG_SU_DUNG);
        audit.log(employee, LOG_DOI_TRANG_THAI_DM, OBJ_THUOC, id, before, snapshot(item));
    }

    public void receive(String id, int quantity, String employee) {
        Thuoc item = medicine(id);
        require(DM_DANG_SU_DUNG.equals(item.getTrangThai()), "Cần mở lại thuốc trước khi nhập kho.");
        require(quantity > 0 && quantity <= Integer.MAX_VALUE - item.getSoLuongTon(),
                "Số lượng nhập phải là số nguyên dương và không vượt giới hạn kho.");
        String before = snapshot(item);
        item.setSoLuongTon(item.getSoLuongTon() + quantity);
        audit.log(employee, LOG_CAP_NHAT_DANH_MUC, OBJ_THUOC, id, before, snapshot(item));
    }

    private Thuoc medicine(String id) {
        Thuoc item = em.find(Thuoc.class, id, LockModeType.PESSIMISTIC_WRITE);
        require(item != null, "Không tìm thấy thuốc.");
        return item;
    }

    private String snapshot(ChuyenKhoa c) {
        return json.writeValueAsString(Map.of("maChuyenKhoa", c.getMaChuyenKhoa(),
                "tenChuyenKhoa", c.getTenChuyenKhoa(), "donGiaKham", c.getDonGiaKham(), "trangThai", c.getTrangThai()));
    }

    private String snapshot(Thuoc t) {
        return json.writeValueAsString(Map.of("maThuoc", t.getMaThuoc(), "tenThuoc", t.getTenThuoc(),
                "donViTinh", t.getDonViTinh(), "donGia", t.getDonGia(),
                "soLuongTon", t.getSoLuongTon(), "trangThai", t.getTrangThai()));
    }
}
