package com.ehealthcare.ehealthcare.service;

import com.ehealthcare.ehealthcare.common.AppConstants;
import com.ehealthcare.ehealthcare.config.CustomUserDetails;
import com.ehealthcare.ehealthcare.entity.NhatKyHeThong;
import com.ehealthcare.ehealthcare.entity.TaiKhoanNhanVien;
import com.ehealthcare.ehealthcare.repository.NhatKyHeThongRepository;
import com.ehealthcare.ehealthcare.repository.TaiKhoanNhanVienRepository;
import com.ehealthcare.ehealthcare.service.admin.AdminAudit;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Dịch vụ ghi nhật ký kiểm toán dùng chung toàn hệ thống (Audit Log - BR20, FR43).
 *
 * <p>Bắt buộc áp dụng cho 06 Use Case theo BR20:
 * <ul>
 *     <li><b>UC04</b>: Quản lý danh mục Chuyên khoa &amp; Thuốc (thêm/sửa/nhập kho/đổi trạng thái)</li>
 *     <li><b>UC05</b>: Cấu hình quy định hệ thống (Ca trực, Chính sách bảo hiểm tại M12)</li>
 *     <li><b>UC10</b>: Lập / sửa Phiếu khám bệnh</li>
 *     <li><b>UC11</b>: Kê / điều chỉnh Đơn thuốc</li>
 *     <li><b>UC14</b>: Xác nhận thanh toán &amp; lập Hóa đơn</li>
 *     <li><b>UC15</b>: Xác nhận cấp phát thuốc trừ kho (BR18) &amp; Báo đơn bất thường (BR19)</li>
 * </ul>
 *
 * <p>Triển khai {@link AdminAudit} để các service quản trị của TV4 ghi nhật ký thống nhất qua dịch vụ dùng chung.
 * Sử dụng {@code Propagation.REQUIRED} để tham gia trực tiếp vào giao dịch ({@code @Transactional})
 * của nghiệp vụ gọi tới: nếu nghiệp vụ rollback, bản ghi nhật ký cũng rollback đồng bộ (NFR04).
 */
@Service
public class AuditLogService implements AdminAudit {

    private static final int MAX_LEN_HANH_DONG = 100;
    private static final int MAX_LEN_DOI_TUONG = 50;
    private static final int MAX_LEN_MA_DOI_TUONG = 30;
    private static final int MAX_LEN_GHI_CHU = 255;

    private final NhatKyHeThongRepository nhatKyHeThongRepository;
    private final TaiKhoanNhanVienRepository taiKhoanNhanVienRepository;
    private final JsonMapper auditJsonMapper;

    public AuditLogService(
            NhatKyHeThongRepository nhatKyHeThongRepository,
            TaiKhoanNhanVienRepository taiKhoanNhanVienRepository,
            JsonMapper jsonMapper) {
        this.nhatKyHeThongRepository = nhatKyHeThongRepository;
        this.taiKhoanNhanVienRepository = taiKhoanNhanVienRepository;
        this.auditJsonMapper = (jsonMapper != null) ? jsonMapper : JsonMapper.builder().build();
    }

    // =========================================================================
    // 0. Điểm nối AdminAudit cho phân hệ Quản trị TV4 (UC04, UC05)
    // =========================================================================

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public void log(String employeeId, String action, String objectType, String objectId,
                    String oldJson, String newJson) {
        ghiNhatKy(employeeId, action, objectType, objectId, oldJson, newJson, null);
    }

    // =========================================================================
    // 1. Phương thức lõi dùng chung (Core BR20 Audit API)
    // =========================================================================

    @Transactional(propagation = Propagation.REQUIRED)
    public NhatKyHeThong ghiNhatKy(
            String maNhanVien,
            String hanhDong,
            String doiTuong,
            String maDoiTuong,
            Object giaTriCu,
            Object giaTriMoi,
            String ghiChu) {

        String validatedMaNV = requireNonBlank(maNhanVien, "MaNhanVien");
        String validatedHanhDong = truncate(requireNonBlank(hanhDong, "HanhDong"), MAX_LEN_HANH_DONG);
        String validatedDoiTuong = truncate(requireNonBlank(doiTuong, "DoiTuong"), MAX_LEN_DOI_TUONG);
        String validatedMaDoiTuong = truncate(requireNonBlank(maDoiTuong, "MaDoiTuong"), MAX_LEN_MA_DOI_TUONG);

        TaiKhoanNhanVien nhanVienRef = taiKhoanNhanVienRepository.getReferenceById(validatedMaNV);

        NhatKyHeThong logEntry = NhatKyHeThong.builder()
                .nhanVien(nhanVienRef)
                .hanhDong(validatedHanhDong)
                .doiTuong(validatedDoiTuong)
                .maDoiTuong(validatedMaDoiTuong)
                .thoiDiem(LocalDateTime.now())
                .giaTriCu(toJson(giaTriCu))
                .giaTriMoi(toJson(giaTriMoi))
                .ghiChu(ghiChu == null ? null : truncate(ghiChu.trim(), MAX_LEN_GHI_CHU))
                .build();

        return nhatKyHeThongRepository.save(logEntry);
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public NhatKyHeThong ghiNhatKy(
            String maNhanVien,
            String hanhDong,
            String doiTuong,
            String maDoiTuong,
            Object giaTriCu,
            Object giaTriMoi) {
        return ghiNhatKy(maNhanVien, hanhDong, doiTuong, maDoiTuong, giaTriCu, giaTriMoi, null);
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public NhatKyHeThong ghiNhatKyTuPhienDangNhap(
            String hanhDong,
            String doiTuong,
            String maDoiTuong,
            Object giaTriCu,
            Object giaTriMoi,
            String ghiChu) {
        String maNhanVien = resolveCurrentMaNhanVien();
        return ghiNhatKy(maNhanVien, hanhDong, doiTuong, maDoiTuong, giaTriCu, giaTriMoi, ghiChu);
    }

    // =========================================================================
    // 2. Các hàm tiện ích chuẩn hóa riêng cho 06 UC thuộc phạm vi BR20
    // =========================================================================

    @Transactional(propagation = Propagation.REQUIRED)
    public NhatKyHeThong logUc04DanhMuc(
            String maNhanVien,
            String hanhDongUc04,
            String doiTuongDanhMuc,
            String maBanGhi,
            Object giaTriCu,
            Object giaTriMoi,
            String ghiChu) {
        return ghiNhatKy(maNhanVien, hanhDongUc04, doiTuongDanhMuc, maBanGhi, giaTriCu, giaTriMoi, ghiChu);
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public NhatKyHeThong logUc05CauHinh(
            String maNhanVien,
            String hanhDongUc05,
            String doiTuongCauHinh,
            String maBanGhi,
            Object cauHinhCu,
            Object cauHinhMoi,
            String ghiChu) {
        String hanhDong = (hanhDongUc05 == null || hanhDongUc05.isBlank())
                ? AppConstants.AuditHanhDong.UC05_LUU_CAU_HINH_HE_THONG
                : hanhDongUc05;
        String doiTuong = (doiTuongCauHinh == null || doiTuongCauHinh.isBlank())
                ? AppConstants.AuditDoiTuong.CA_TRUC
                : doiTuongCauHinh;
        return ghiNhatKy(maNhanVien, hanhDong, doiTuong, maBanGhi, cauHinhCu, cauHinhMoi, ghiChu);
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public NhatKyHeThong logUc10PhieuKham(
            String maNhanVien,
            boolean laCapNhat,
            String maPhieuKham,
            Object phieuKhamCu,
            Object phieuKhamMoi,
            String ghiChu) {
        String hanhDong = laCapNhat
                ? AppConstants.AuditHanhDong.UC10_SUA_PHIEU_KHAM
                : AppConstants.AuditHanhDong.UC10_LAP_PHIEU_KHAM;
        return ghiNhatKy(
                maNhanVien,
                hanhDong,
                AppConstants.AuditDoiTuong.PHIEU_KHAM,
                maPhieuKham,
                phieuKhamCu,
                phieuKhamMoi,
                ghiChu);
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public NhatKyHeThong logUc11DonThuoc(
            String maNhanVien,
            boolean laCapNhat,
            String maPhieuKham,
            Object donThuocCu,
            Object donThuocMoi,
            String ghiChu) {
        String hanhDong = laCapNhat
                ? AppConstants.AuditHanhDong.UC11_SUA_DON_THUOC
                : AppConstants.AuditHanhDong.UC11_KE_DON_THUOC;
        return ghiNhatKy(
                maNhanVien,
                hanhDong,
                AppConstants.AuditDoiTuong.CHI_TIET_DON_THUOC,
                maPhieuKham,
                donThuocCu,
                donThuocMoi,
                ghiChu);
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public NhatKyHeThong logUc14ThanhToan(
            String maNhanVien,
            String maHoaDon,
            Object hoaDonCu,
            Object hoaDonMoi,
            String ghiChu) {
        return ghiNhatKy(
                maNhanVien,
                AppConstants.AuditHanhDong.UC14_THANH_TOAN_HOA_DON,
                AppConstants.AuditDoiTuong.HOA_DON,
                maHoaDon,
                hoaDonCu,
                hoaDonMoi,
                ghiChu);
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public NhatKyHeThong logUc15PhatThuoc(
            String maNhanVien,
            String maPhieuKham,
            Object trangThaiVaTonKhoCu,
            Object trangThaiVaTonKhoMoi,
            String ghiChu) {
        return ghiNhatKy(
                maNhanVien,
                AppConstants.AuditHanhDong.UC15_PHAT_THUOC_TRU_KHO,
                AppConstants.AuditDoiTuong.PHIEU_KHAM,
                maPhieuKham,
                trangThaiVaTonKhoCu,
                trangThaiVaTonKhoMoi,
                ghiChu);
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public NhatKyHeThong logUc15BaoDonBatThuong(
            String maNhanVien,
            String maPhieuKham,
            Object trangThaiCu,
            Object trangThaiMoi,
            String lyDoBatThuong) {
        return ghiNhatKy(
                maNhanVien,
                AppConstants.AuditHanhDong.UC15_BAO_DON_BAT_THUONG,
                AppConstants.AuditDoiTuong.PHIEU_KHAM,
                maPhieuKham,
                trangThaiCu,
                trangThaiMoi,
                lyDoBatThuong);
    }

    // =========================================================================
    // 3. Tra cứu nhật ký phục vụ đối soát
    // =========================================================================

    @Transactional(readOnly = true)
    public List<NhatKyHeThong> layLichSuTheoBanGhi(String doiTuong, String maDoiTuong) {
        return nhatKyHeThongRepository.findByDoiTuongAndMaDoiTuongOrderByThoiDiemDesc(doiTuong, maDoiTuong);
    }

    @Transactional(readOnly = true)
    public List<NhatKyHeThong> layLichSuTheoNhanVien(String maNhanVien, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 500));
        return nhatKyHeThongRepository.findByNhanVien_MaNhanVienOrderByThoiDiemDesc(
                maNhanVien, PageRequest.of(0, safeLimit));
    }

    @Transactional(readOnly = true)
    public List<NhatKyHeThong> layNhatKyGanNhat(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 500));
        return nhatKyHeThongRepository.findAllByOrderByThoiDiemDesc(PageRequest.of(0, safeLimit));
    }

    // =========================================================================
    // 4. Tuần tự hóa JSON an toàn & hỗ trợ nội bộ
    // =========================================================================

    /**
     * Chuyển đổi đối tượng sang chuỗi JSON chuẩn UTF-8 để lưu vào {@code GiaTriCu}/{@code GiaTriMoi}.
     * Nếu đầu vào đã là chuỗi JSON hợp lệ (object/array), giữ nguyên không escape kép.
     */
    public String toJson(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof String str) {
            String trimmed = str.trim();
            if ((trimmed.startsWith("{") && trimmed.endsWith("}"))
                    || (trimmed.startsWith("[") && trimmed.endsWith("]"))) {
                try {
                    auditJsonMapper.readTree(trimmed);
                    return trimmed;
                } catch (JacksonException ignored) {
                    // Không phải JSON hợp lệ -> tuần tự hóa như chuỗi JSON bình thường bên dưới
                }
            }
        }
        try {
            return auditJsonMapper.writeValueAsString(value);
        } catch (JacksonException ex) {
            throw new IllegalStateException("Không thể chuyển đổi dữ liệu kiểm toán sang JSON: " + ex.getMessage(), ex);
        }
    }

    private String resolveCurrentMaNhanVien() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated() || authentication.getName() == null) {
            throw new IllegalStateException("Không xác định được tài khoản nhân viên đang đăng nhập để ghi Audit Log.");
        }
        if (authentication.getPrincipal() instanceof CustomUserDetails user) {
            return user.getMaNhanVien();
        }
        String tenDangNhap = authentication.getName();
        return taiKhoanNhanVienRepository.findByTenDangNhap(tenDangNhap)
                .map(TaiKhoanNhanVien::getMaNhanVien)
                .orElseThrow(() -> new IllegalStateException(
                        "Không tìm thấy hồ sơ TaiKhoanNhanVien cho tài khoản: " + tenDangNhap));
    }

    private String requireNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Trường bắt buộc của NhatKyHeThong không được để trống: " + fieldName);
        }
        return value.trim();
    }

    private String truncate(String value, int maxLength) {
        if (value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }
}
