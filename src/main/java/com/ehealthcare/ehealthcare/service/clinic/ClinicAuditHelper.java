package com.ehealthcare.ehealthcare.service.clinic;

import com.ehealthcare.ehealthcare.entity.NhatKyHeThong;
import com.ehealthcare.ehealthcare.entity.TaiKhoanNhanVien;
import com.ehealthcare.ehealthcare.repository.NhatKyHeThongRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;

/**
 * Helper ghi Nhật ký hệ thống (BR20) cho Phân hệ Phòng khám (UC10, UC11)
 * tuân thủ tuyệt đối các ràng buộc CHECK của bảng {@code NhatKyHeThong} trong V1__init_schema.sql.
 * (Khi TV3 gộp AuditLogService chung, có thể chuyển delegate vào AuditLogService chỉ trong 1 dòng).
 */
@Component
@RequiredArgsConstructor
public class ClinicAuditHelper {

    private final NhatKyHeThongRepository nhatKyHeThongRepository;

    @Transactional
    public void record(TaiKhoanNhanVien nhanVien,
                       String hanhDong,
                       String doiTuong,
                       String maDoiTuong,
                       Object giaTriCu,
                       Object giaTriMoi,
                       String ghiChu) {
        if (nhanVien == null) {
            return;
        }
        NhatKyHeThong logEntry = NhatKyHeThong.builder()
                .nhanVien(nhanVien)
                .hanhDong(hanhDong)
                .doiTuong(doiTuong)
                .maDoiTuong(maDoiTuong)
                .thoiDiem(LocalDateTime.now())
                .giaTriCu(giaTriCu != null ? toJson(giaTriCu) : null)
                .giaTriMoi(giaTriMoi != null ? toJson(giaTriMoi) : null)
                .ghiChu(ghiChu != null && ghiChu.length() > 255 ? ghiChu.substring(0, 255) : ghiChu)
                .build();
        nhatKyHeThongRepository.save(logEntry);
    }

    /**
     * Chuyển đổi Map / List / giá trị cơ bản sang chuỗi JSON chuẩn UTF-8 không phụ thuộc phiên bản Jackson 2/3.
     */
    public static String toJson(Object value) {
        if (value == null) {
            return "null";
        }
        if (value instanceof String s) {
            return "\"" + escapeJson(s) + "\"";
        }
        if (value instanceof Number || value instanceof Boolean) {
            return String.valueOf(value);
        }
        if (value instanceof Map<?, ?> map) {
            StringBuilder sb = new StringBuilder("{");
            boolean first = true;
            for (Map.Entry<?, ?> e : map.entrySet()) {
                if (!first) sb.append(",");
                first = false;
                sb.append("\"").append(escapeJson(String.valueOf(e.getKey()))).append("\":");
                sb.append(toJson(e.getValue()));
            }
            sb.append("}");
            return sb.toString();
        }
        if (value instanceof Collection<?> col) {
            StringBuilder sb = new StringBuilder("[");
            boolean first = true;
            for (Object item : col) {
                if (!first) sb.append(",");
                first = false;
                sb.append(toJson(item));
            }
            sb.append("]");
            return sb.toString();
        }
        return "\"" + escapeJson(String.valueOf(value)) + "\"";
    }

    private static String escapeJson(String s) {
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\r", "\\r")
                .replace("\n", "\\n")
                .replace("\t", "\\t");
    }
}
