package com.ehealthcare.ehealthcare.service;

import com.ehealthcare.ehealthcare.common.AppConstants;
import com.ehealthcare.ehealthcare.entity.NhatKyHeThong;
import com.ehealthcare.ehealthcare.entity.TaiKhoanNhanVien;
import com.ehealthcare.ehealthcare.repository.NhatKyHeThongRepository;
import com.ehealthcare.ehealthcare.repository.TaiKhoanNhanVienRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("AuditLogService - Kiểm thử ghi nhật ký BR20 cho 6 UC (UC04, 05, 10, 11, 14, 15)")
class AuditLogServiceTest {

    @Mock
    private NhatKyHeThongRepository nhatKyHeThongRepository;

    @Mock
    private TaiKhoanNhanVienRepository taiKhoanNhanVienRepository;

    private JsonMapper jsonMapper;
    private AuditLogService auditLogService;

    @BeforeEach
    void setUp() {
        jsonMapper = JsonMapper.builder().build();
        auditLogService = new AuditLogService(nhatKyHeThongRepository, taiKhoanNhanVienRepository, jsonMapper);
        lenient().when(taiKhoanNhanVienRepository.getReferenceById(anyString()))
                .thenAnswer(invocation -> {
                    TaiKhoanNhanVien ref = new TaiKhoanNhanVien();
                    ref.setMaNhanVien(invocation.getArgument(0));
                    return ref;
                });
        lenient().when(nhatKyHeThongRepository.save(any(NhatKyHeThong.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("UC04: Ghi nhật ký nhập kho thuốc lưu đủ đối tượng, mã thuốc và JSON tồn kho cũ/mới")
    void testLogUc04NhapKhoThuoc() {
        Map<String, Object> oldStock = Map.of("maThuoc", "TH001", "soLuongTon", 15, "donGia", new BigDecimal("4000"));
        Map<String, Object> newStock = Map.of("maThuoc", "TH001", "soLuongTon", 415, "donGia", new BigDecimal("4000"));

        NhatKyHeThong saved = auditLogService.logUc04DanhMuc(
                "NVQL01",
                AppConstants.AuditHanhDong.UC04_NHAP_KHO_THUOC,
                AppConstants.AuditDoiTuong.THUOC,
                "TH001",
                oldStock,
                newStock,
                "Nhập thêm 400 viên Paracetamol 500mg"
        );

        assertEquals("NVQL01", saved.getNhanVien().getMaNhanVien());
        assertEquals(AppConstants.AuditHanhDong.UC04_NHAP_KHO_THUOC, saved.getHanhDong());
        assertEquals("Thuoc", saved.getDoiTuong());
        assertEquals("TH001", saved.getMaDoiTuong());
        assertNotNull(saved.getThoiDiem());

        JsonNode oldJson = jsonMapper.readTree(saved.getGiaTriCu());
        JsonNode newJson = jsonMapper.readTree(saved.getGiaTriMoi());
        assertEquals(15, oldJson.get("soLuongTon").asInt());
        assertEquals(415, newJson.get("soLuongTon").asInt());
    }

    @Test
    @DisplayName("UC05: Ghi nhật ký cấu hình M12 lưu JSON lớn không mất cấu trúc")
    void testLogUc05CauHinhHeThong() {
        Map<String, Object> oldConfig = Map.of(
                "loaiBaoHiem", List.of(Map.of("ma", "BH1", "tyLe", new BigDecimal("50.00"), "mucToiDa", new BigDecimal("500000")))
        );
        Map<String, Object> newConfig = Map.of(
                "loaiBaoHiem", List.of(Map.of("ma", "BH1", "tyLe", new BigDecimal("60.00"), "mucToiDa", new BigDecimal("600000")))
        );

        NhatKyHeThong saved = auditLogService.logUc05CauHinh(
                "NVQL01",
                AppConstants.AuditHanhDong.UC05_LUU_CAU_HINH_BAO_HIEM,
                AppConstants.AuditDoiTuong.LOAI_BAO_HIEM,
                "BH1",
                oldConfig,
                newConfig,
                "Điều chỉnh quyền lợi BH Loại 1"
        );

        assertEquals("LoaiBaoHiem", saved.getDoiTuong());
        assertEquals("BH1", saved.getMaDoiTuong());
        assertTrue(saved.getGiaTriMoi().contains("600000"));
        assertEquals(60.0, jsonMapper.readTree(saved.getGiaTriMoi()).get("loaiBaoHiem").get(0).get("tyLe").asDouble());
    }

    @Test
    @DisplayName("UC10 & UC11: Ghi nhật ký lập phiếu khám (giaTriCu = null) và kê đơn thuốc (liều lẻ 0.5)")
    void testLogUc10AndUc11() {
        Map<String, Object> phieuMoi = Map.of(
                "maPhieuKham", "PK-20261130-018",
                "chanDoan", "Viêm họng cấp",
                "donGiaKhamTaiThoiDiem", new BigDecimal("150000"),
                "trangThaiDon", AppConstants.TrangThaiDon.CHO_THANH_TOAN
        );

        NhatKyHeThong logUc10 = auditLogService.logUc10PhieuKham(
                "NVBS01", false, "PK-20261130-018", null, phieuMoi, null);

        assertNull(logUc10.getGiaTriCu());
        assertEquals(AppConstants.AuditHanhDong.UC10_LAP_PHIEU_KHAM, logUc10.getHanhDong());
        assertEquals("PhieuKham", logUc10.getDoiTuong());

        List<Map<String, Object>> donThuocMoi = List.of(
                Map.of("maThuoc", "TH001", "tongSoLuong", 10, "lieuSang", new BigDecimal("0.5"), "thoiDiemUong", "Sau khi ăn")
        );
        NhatKyHeThong logUc11 = auditLogService.logUc11DonThuoc(
                "NVBS01", false, "PK-20261130-018", null, donThuocMoi, "Kê đơn lần đầu");

        assertEquals(AppConstants.AuditHanhDong.UC11_KE_DON_THUOC, logUc11.getHanhDong());
        assertEquals("ChiTietDonThuoc", logUc11.getDoiTuong());
        JsonNode items = jsonMapper.readTree(logUc11.getGiaTriMoi());
        assertEquals(0.5, items.get(0).get("lieuSang").asDouble());
    }

    @Test
    @DisplayName("UC14 & UC15: Ghi nhật ký thanh toán hóa đơn, cấp phát thuốc trừ kho và báo đơn bất thường BR19")
    void testLogUc14AndUc15() {
        Map<String, Object> hoaDonMoi = new LinkedHashMap<>();
        hoaDonMoi.put("maHoaDon", "HD-20261130-018");
        hoaDonMoi.put("tongChiPhi", new BigDecimal("400000"));
        hoaDonMoi.put("tienBHChiTra", new BigDecimal("320000"));
        hoaDonMoi.put("tienBNThucThu", new BigDecimal("80000"));
        hoaDonMoi.put("ngayThanhToan", LocalDateTime.of(2026, 11, 30, 8, 42));

        NhatKyHeThong logUc14 = auditLogService.logUc14ThanhToan(
                "NVQT01", "HD-20261130-018", null, hoaDonMoi, "Thu tiền mặt tại quầy");

        assertEquals("HoaDon", logUc14.getDoiTuong());
        assertEquals("HD-20261130-018", logUc14.getMaDoiTuong());
        assertTrue(logUc14.getGiaTriMoi().contains("2026-11-30T08:42:00"));

        NhatKyHeThong logUc15Phat = auditLogService.logUc15PhatThuoc(
                "NVQT01",
                "PK-20261130-018",
                Map.of("trangThaiDon", "Chờ phát thuốc", "tonKhoTH001", 420),
                Map.of("trangThaiDon", "Đã phát thuốc", "tonKhoTH001", 410),
                "Đã bàn giao đủ thuốc"
        );
        assertEquals(AppConstants.AuditHanhDong.UC15_PHAT_THUOC_TRU_KHO, logUc15Phat.getHanhDong());

        NhatKyHeThong logUc15Br19 = auditLogService.logUc15BaoDonBatThuong(
                "NVQT01",
                "PK-20261130-018",
                Map.of("trangThaiDon", "Chờ phát thuốc"),
                Map.of("trangThaiDon", "Tạm dừng xác nhận"),
                "Liều Amoxicillin cao bất thường cho bệnh nhi"
        );
        assertEquals(AppConstants.AuditHanhDong.UC15_BAO_DON_BAT_THUONG, logUc15Br19.getHanhDong());
        assertEquals("Liều Amoxicillin cao bất thường cho bệnh nhi", logUc15Br19.getGhiChu());
    }

    @Test
    @DisplayName("Chuỗi JSON hợp lệ truyền trực tiếp không bị escape kép")
    void testPreformattedJsonNotDoubleEscaped() {
        String rawJson = "{\"trangThai\":\"Chờ phát thuốc\"}";
        assertEquals(rawJson, auditLogService.toJson(rawJson));
    }

    @Test
    @DisplayName("Tự động lấy MaNhanVien từ phiên đăng nhập Spring Security")
    void testGhiNhatKyTuPhienDangNhap() {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("mai.quaythuoc", "secret", List.of())
        );
        TaiKhoanNhanVien nv = new TaiKhoanNhanVien();
        nv.setMaNhanVien("NVQT01");
        nv.setTenDangNhap("mai.quaythuoc");
        when(taiKhoanNhanVienRepository.findByTenDangNhap("mai.quaythuoc")).thenReturn(Optional.of(nv));

        auditLogService.ghiNhatKyTuPhienDangNhap(
                AppConstants.AuditHanhDong.UC14_THANH_TOAN_HOA_DON,
                AppConstants.AuditDoiTuong.HOA_DON,
                "HD-001",
                null,
                Map.of("trangThai", "Đã thanh toán"),
                null
        );

        ArgumentCaptor<NhatKyHeThong> captor = ArgumentCaptor.forClass(NhatKyHeThong.class);
        verify(nhatKyHeThongRepository).save(captor.capture());
        assertEquals("NVQT01", captor.getValue().getNhanVien().getMaNhanVien());
    }

    @Test
    @DisplayName("Từ chối ghi log nếu thiếu trường bắt buộc (MaNhanVien, HanhDong, DoiTuong, MaDoiTuong)")
    void testValidationRequiredFields() {
        assertThrows(IllegalArgumentException.class, () ->
                auditLogService.ghiNhatKy(" ", "Action", "HoaDon", "HD01", null, null));
        assertThrows(IllegalArgumentException.class, () ->
                auditLogService.ghiNhatKy("NV01", "", "HoaDon", "HD01", null, null));
        assertThrows(IllegalArgumentException.class, () ->
                auditLogService.ghiNhatKy("NV01", "Action", null, "HD01", null, null));
        assertThrows(IllegalArgumentException.class, () ->
                auditLogService.ghiNhatKy("NV01", "Action", "HoaDon", " ", null, null));
    }
}
