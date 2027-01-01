package com.ehealthcare.ehealthcare.service.admin;

import com.ehealthcare.ehealthcare.entity.NhatKyHeThong;
import com.ehealthcare.ehealthcare.entity.TaiKhoanNhanVien;
import com.ehealthcare.ehealthcare.repository.NhatKyHeThongRepository;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Fallback;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;

/** Điểm nối BR20. Bean của TV3 có thể implement trực tiếp hoặc qua adapter. */
public interface AdminAudit {
    void log(String employeeId, String action, String objectType, String objectId,
             String oldJson, String newJson);
}

@Component
@Fallback
@RequiredArgsConstructor
class JpaAdminAudit implements AdminAudit {
    private final NhatKyHeThongRepository logs;
    private final EntityManager em;

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void log(String employeeId, String action, String objectType, String objectId,
                    String oldJson, String newJson) {
        logs.save(NhatKyHeThong.builder()
                .nhanVien(em.getReference(TaiKhoanNhanVien.class, employeeId))
                .thoiDiem(LocalDateTime.now()).hanhDong(action)
                .doiTuong(objectType).maDoiTuong(objectId)
                .giaTriCu(oldJson).giaTriMoi(newJson).build());
    }
}
