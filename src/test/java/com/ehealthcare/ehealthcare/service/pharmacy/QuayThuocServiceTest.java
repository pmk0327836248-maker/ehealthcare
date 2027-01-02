package com.ehealthcare.ehealthcare.service.pharmacy;

import com.ehealthcare.ehealthcare.common.AppConstants;
import com.ehealthcare.ehealthcare.common.BusinessException;
import com.ehealthcare.ehealthcare.dto.pharmacy.ChiPhiTamTinhDto;
import com.ehealthcare.ehealthcare.dto.pharmacy.ChiTietThuocViewDto;
import com.ehealthcare.ehealthcare.dto.pharmacy.HoaDonBm5Dto;
import com.ehealthcare.ehealthcare.dto.pharmacy.KetQuaThaoTacQuayThuocDto;
import com.ehealthcare.ehealthcare.dto.pharmacy.KetQuaTraCuuDto;
import com.ehealthcare.ehealthcare.dto.pharmacy.PhieuKhamQuayThuocDto;
import com.ehealthcare.ehealthcare.dto.pharmacy.PhieuKhamQuayThuocDto.TrangThaiManHinh;
import com.ehealthcare.ehealthcare.entity.BacSi;
import com.ehealthcare.ehealthcare.entity.BenhNhan;
import com.ehealthcare.ehealthcare.entity.ChiTietDonThuoc;
import com.ehealthcare.ehealthcare.entity.ChuyenKhoa;
import com.ehealthcare.ehealthcare.entity.HoaDon;
import com.ehealthcare.ehealthcare.entity.LoaiBaoHiem;
import com.ehealthcare.ehealthcare.entity.PhieuKham;
import com.ehealthcare.ehealthcare.entity.TaiKhoanNhanVien;
import com.ehealthcare.ehealthcare.entity.TheBaoHiem;
import com.ehealthcare.ehealthcare.entity.Thuoc;
import com.ehealthcare.ehealthcare.repository.ChiTietDonThuocRepository;
import com.ehealthcare.ehealthcare.repository.HoaDonRepository;
import com.ehealthcare.ehealthcare.repository.LoaiBaoHiemRepository;
import com.ehealthcare.ehealthcare.repository.PhieuKhamRepository;
import com.ehealthcare.ehealthcare.repository.TaiKhoanNhanVienRepository;
import com.ehealthcare.ehealthcare.repository.TheBaoHiemRepository;
import com.ehealthcare.ehealthcare.repository.ThuocRepository;
import com.ehealthcare.ehealthcare.service.AuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("QuayThuocService - Kiểm thử trọn bộ UC13, UC14 (M07/BM5), UC15 (BR18/BR19), QĐ1 & NFR05")
class QuayThuocServiceTest {

    @Mock
    private PhieuKhamRepository phieuKhamRepository;
    @Mock
    private ChiTietDonThuocRepository chiTietDonThuocRepository;
    @Mock
    private HoaDonRepository hoaDonRepository;
    @Mock
    private TheBaoHiemRepository theBaoHiemRepository;
    @Mock
    private LoaiBaoHiemRepository loaiBaoHiemRepository;
    @Mock
    private ThuocRepository thuocRepository;
    @Mock
    private TaiKhoanNhanVienRepository taiKhoanNhanVienRepository;
    @Mock
    private AuditLogService auditLogService;

    private QuayThuocService quayThuocService;

    @BeforeEach
    void setUp() {
        quayThuocService = new QuayThuocService(
                phieuKhamRepository,
                chiTietDonThuocRepository,
                hoaDonRepository,
                theBaoHiemRepository,
                loaiBaoHiemRepository,
                thuocRepository,
                taiKhoanNhanVienRepository,
                auditLogService
        );
    }

    // =========================================================================
    // GIAI ĐOẠN 1 + SỬA LỖI: UC13, QĐ1, NFR05, THẺ HẾT HẠN & BR19
    // =========================================================================

    @Test
    @DisplayName("UC13 + M06a (Hình 3.37): Tra cứu PK-20261130-018 chưa thanh toán -> tính đúng QĐ1 & khóa phát thuốc BR10")
    void testTraCuuChuaThanhToanMoM06a() {
        PhieuKham pk = createSamplePhieuKham("PK-20261130-018", AppConstants.TrangThaiDon.CHO_THANH_TOAN);
        TheBaoHiem card = createCard(pk.getBenhNhan(), "BH-2026-00412", createLoaiBH("BH2", "Bảo hiểm Loại 2", "80.00", "1000000"));
        List<ChiTietDonThuoc> items = createSamplePrescription(pk);

        when(phieuKhamRepository.findDetailByMaPhieuKhamIgnoreCase("PK-20261130-018")).thenReturn(Optional.of(pk));
        when(hoaDonRepository.findByMaPhieuKhamIn(anyCollection())).thenReturn(List.of());
        when(theBaoHiemRepository.findByMaBenhNhanInPrioritizingActive(anyCollection(), eq(AppConstants.TrangThaiTheBH.DANG_HIEU_LUC)))
                .thenReturn(List.of(card));
        when(theBaoHiemRepository.findByMaBenhNhanPrioritizingActive("BN001", AppConstants.TrangThaiTheBH.DANG_HIEU_LUC))
                .thenReturn(List.of(card));
        when(chiTietDonThuocRepository.findByMaPhieuKhamWithThuoc("PK-20261130-018")).thenReturn(items);
        when(hoaDonRepository.findDetailByMaPhieuKham("PK-20261130-018")).thenReturn(Optional.empty());

        KetQuaTraCuuDto kq = quayThuocService.traCuuPhieuKham("PK-20261130-018", null);

        assertTrue(kq.isDaTimKiem());
        assertTrue(kq.isTimThay());
        PhieuKhamQuayThuocDto view = kq.getPhieuKhamDangChon();
        assertNotNull(view);

        assertEquals(TrangThaiManHinh.M06A_CHO_THANH_TOAN, view.getTrangThaiManHinh());
        assertFalse(view.isDaThanhToan());
        assertTrue(view.isDangKhoaPhatThuoc());
        assertFalse(view.isChoPhepPhatThuoc());
        assertTrue(view.isChoPhepThanhToan());

        assertEquals(new BigDecimal("150000"), view.getChiPhi().getTienKham());
        assertEquals(new BigDecimal("250000"), view.getChiPhi().getTienThuoc());
        assertEquals(new BigDecimal("400000"), view.getChiPhi().getTongChiPhi());
        assertEquals(new BigDecimal("320000"), view.getChiPhi().getTienBHChiTra());
        assertEquals(new BigDecimal("80000"), view.getChiPhi().getTienBNThucThu());
        assertEquals("40.000 + 210.000 = 250.000 VNĐ", view.getBieuThucTongTienThuoc());

        assertEquals(2, view.getDanhSachThuoc().size());
        ChiTietThuocViewDto thuoc1 = view.getDanhSachThuoc().get(0);
        assertEquals("Sáng 1 — Trưa 0 — Chiều 1 — Tối 0", thuoc1.getMoTaLieuDung());
        assertEquals("Uống SAU KHI ĂN", thuoc1.getThoiDiemUongHienThi());
    }

    @Test
    @DisplayName("Sửa lỗi GĐ1: Thẻ bảo hiểm hết hạn (THE006) phải tự động chuyển về KBH (0%), không áp giảm BH")
    void testTheHetHanKhongApDungGiamGiaBH() {
        PhieuKham pk = createSamplePhieuKham("PK-20270102-006", AppConstants.TrangThaiDon.CHO_THANH_TOAN);
        LoaiBaoHiem bh1 = createLoaiBH("BH1", "Loại 1", "50.00", "500000");
        LoaiBaoHiem kbh = createLoaiBH("KBH", "Không bảo hiểm", "0.00", "0");

        TheBaoHiem expiredCard = new TheBaoHiem();
        expiredCard.setMaTheTu("THE006");
        expiredCard.setBenhNhan(pk.getBenhNhan());
        expiredCard.setLoaiBaoHiem(bh1);
        expiredCard.setTrangThai(AppConstants.THE_HET_HIEU_LUC);
        expiredCard.setNgayCap(LocalDate.now().minusYears(1));
        expiredCard.setNgayHetHan(LocalDate.now().minusDays(1));

        when(theBaoHiemRepository.findByMaBenhNhanPrioritizingActive("BN001", AppConstants.TrangThaiTheBH.DANG_HIEU_LUC))
                .thenReturn(List.of(expiredCard));
        when(loaiBaoHiemRepository.findById(AppConstants.MaLoaiBH.KHONG_BH)).thenReturn(Optional.of(kbh));
        when(chiTietDonThuocRepository.findByMaPhieuKhamWithThuoc("PK-20270102-006")).thenReturn(createSamplePrescription(pk));
        when(hoaDonRepository.findDetailByMaPhieuKham("PK-20270102-006")).thenReturn(Optional.empty());

        PhieuKhamQuayThuocDto view = quayThuocService.buildChiTietPhieuKham(pk);

        assertTrue(view.isTheHetHan());
        assertEquals("KBH", view.getChiPhi().getMaLoaiBH());
        assertEquals(BigDecimal.ZERO, view.getChiPhi().getTienBHChiTra());
        assertEquals(new BigDecimal("400000"), view.getChiPhi().getTienBNThucThu());
        assertNotNull(view.getCanhBaoTrangThai());
        assertTrue(view.getCanhBaoTrangThai().contains("Không bảo hiểm"));
    }

    @Test
    @DisplayName("UC13 + M06b (Alt 3a / Hình 3.38): Phiếu đã thanh toán & chờ phát thuốc -> mở thẳng M06b mở khóa phát thuốc")
    void testTraCuuDaThanhToanChoPhatMoM06b() {
        PhieuKham pk = createSamplePhieuKham("PK-20261130-018", AppConstants.TrangThaiDon.CHO_PHAT_THUOC);
        LoaiBaoHiem l2 = createLoaiBH("BH2", "Bảo hiểm Loại 2", "80.00", "1000000");
        TheBaoHiem card = createCard(pk.getBenhNhan(), "BH-2026-00412", l2);
        List<ChiTietDonThuoc> items = createSamplePrescription(pk);
        HoaDon hd = createPaidInvoice("HD-20261130-018", pk, l2, "150000", "250000", "400000", "320000", "80000");

        when(phieuKhamRepository.findDetailByMaPhieuKhamIgnoreCase("0901234567")).thenReturn(Optional.empty());
        when(phieuKhamRepository.searchForPharmacy(eq("0901234567"), any(Pageable.class))).thenReturn(List.of(pk));
        when(hoaDonRepository.findByMaPhieuKhamIn(anyCollection())).thenReturn(List.of(hd));
        when(theBaoHiemRepository.findByMaBenhNhanInPrioritizingActive(anyCollection(), eq(AppConstants.TrangThaiTheBH.DANG_HIEU_LUC)))
                .thenReturn(List.of(card));
        when(theBaoHiemRepository.findByMaBenhNhanPrioritizingActive("BN001", AppConstants.TrangThaiTheBH.DANG_HIEU_LUC))
                .thenReturn(List.of(card));
        when(chiTietDonThuocRepository.findByMaPhieuKhamWithThuoc("PK-20261130-018")).thenReturn(items);
        when(hoaDonRepository.findDetailByMaPhieuKham("PK-20261130-018")).thenReturn(Optional.of(hd));

        KetQuaTraCuuDto kq = quayThuocService.traCuuPhieuKham("0901234567", null);

        assertTrue(kq.isTimThay());
        PhieuKhamQuayThuocDto view = kq.getPhieuKhamDangChon();
        assertEquals(TrangThaiManHinh.M06B_CHO_PHAT_THUOC, view.getTrangThaiManHinh());
        assertTrue(view.isDaThanhToan());
        assertTrue(view.isChoPhepPhatThuoc());
        assertFalse(view.isDangKhoaPhatThuoc());
        assertEquals("Đã thu lúc 08:42 – 30/11/2026", view.getChiPhi().getNgayThanhToanText());
    }

    @Test
    @DisplayName("NFR05 + QĐ1: Kiểm thử làm tròn HALF_UP (>= 0,5 đồng làm tròn lên) và áp trần trước khi làm tròn")
    void testNfr05RoundingAndCap() {
        LoaiBaoHiem loai1 = createLoaiBH("BH1", "Bảo hiểm Loại 1", "50.00", "500000");
        ChiPhiTamTinhDto kq1 = quayThuocService.tinhChiPhiTamTinh(
                new BigDecimal("1001"), BigDecimal.ZERO, loai1, false, false);
        assertEquals(new BigDecimal("501"), kq1.getTienBHChiTra());
        assertEquals(new BigDecimal("500"), kq1.getTienBNThucThu());

        ChiPhiTamTinhDto kq2 = quayThuocService.tinhChiPhiTamTinh(
                new BigDecimal("500000"), new BigDecimal("1500000"), loai1, false, false);
        assertEquals(new BigDecimal("2000000"), kq2.getTongChiPhi());
        assertEquals(new BigDecimal("500000"), kq2.getTienBHChiTra());
        assertEquals(new BigDecimal("1500000"), kq2.getTienBNThucThu());

        LoaiBaoHiem kbh = createLoaiBH("KBH", "Không bảo hiểm", "0.00", "0");
        ChiPhiTamTinhDto kq3 = quayThuocService.tinhChiPhiTamTinh(
                new BigDecimal("150000"), new BigDecimal("85000"), kbh, false, false);
        assertEquals(BigDecimal.ZERO, kq3.getTienBHChiTra());
        assertEquals(new BigDecimal("235000"), kq3.getTienBNThucThu());
    }

    @Test
    @DisplayName("UC13-2a: Không tìm thấy phiếu khám trả về thông báo lỗi rõ ràng")
    void testKhongTimThayPhieuKham() {
        when(phieuKhamRepository.findDetailByMaPhieuKhamIgnoreCase("KHONG-TON-TAI")).thenReturn(Optional.empty());
        when(phieuKhamRepository.searchForPharmacy(eq("KHONG-TON-TAI"), any(Pageable.class))).thenReturn(List.of());

        KetQuaTraCuuDto kq = quayThuocService.traCuuPhieuKham("KHONG-TON-TAI", null);

        assertTrue(kq.isDaTimKiem());
        assertFalse(kq.isTimThay());
        assertNull(kq.getPhieuKhamDangChon());
        assertTrue(kq.getThongBaoLoi().contains("Không tìm thấy"));
    }

    @Test
    @DisplayName("BR19: Đơn trạng thái 'Tạm dừng xác nhận' phải khóa CẢ thanh toán lẫn cấp phát")
    void testDonTamDungXacNhanBr19() {
        PhieuKham pk = createSamplePhieuKham("PK-20261130-019", AppConstants.TrangThaiDon.TAM_DUNG_XAC_NHAN);
        pk.setLyDoBatThuong("Nghi ngờ sai liều Amoxicillin, chờ bác sĩ xác nhận lại");

        LoaiBaoHiem l1 = createLoaiBH("BH1", "Bảo hiểm Loại 1", "50.00", "500000");
        TheBaoHiem card = createCard(pk.getBenhNhan(), "BH-2026-00412", l1);
        List<ChiTietDonThuoc> items = createSamplePrescription(pk);

        when(theBaoHiemRepository.findByMaBenhNhanPrioritizingActive("BN001", AppConstants.TrangThaiTheBH.DANG_HIEU_LUC))
                .thenReturn(List.of(card));
        when(chiTietDonThuocRepository.findByMaPhieuKhamWithThuoc("PK-20261130-019")).thenReturn(items);
        when(hoaDonRepository.findDetailByMaPhieuKham("PK-20261130-019")).thenReturn(Optional.empty());

        PhieuKhamQuayThuocDto view = quayThuocService.buildChiTietPhieuKham(pk);

        assertEquals(TrangThaiManHinh.TAM_DUNG_BR19, view.getTrangThaiManHinh());
        assertTrue(view.isTamDungBatThuong());
        assertFalse(view.isChoPhepThanhToan());
        assertFalse(view.isChoPhepPhatThuoc());
        assertTrue(view.isDangKhoaPhatThuoc());
    }

    @Test
    @DisplayName("UC14-1b: Thiếu đơn giá khám phải khóa thanh toán và cảnh báo quản lý")
    void testThieuDonGiaKhoaThanhToanUc14_1b() {
        PhieuKham pk = createSamplePhieuKham("PK-20261130-022", AppConstants.TrangThaiDon.CHO_THANH_TOAN);
        pk.setDonGiaKhamTaiThoiDiem(null);

        LoaiBaoHiem l1 = createLoaiBH("BH1", "Bảo hiểm Loại 1", "50.00", "500000");
        TheBaoHiem card = createCard(pk.getBenhNhan(), "BH-2026-00412", l1);
        List<ChiTietDonThuoc> items = createSamplePrescription(pk);

        when(theBaoHiemRepository.findByMaBenhNhanPrioritizingActive("BN001", AppConstants.TrangThaiTheBH.DANG_HIEU_LUC))
                .thenReturn(List.of(card));
        when(chiTietDonThuocRepository.findByMaPhieuKhamWithThuoc("PK-20261130-022")).thenReturn(items);
        when(hoaDonRepository.findDetailByMaPhieuKham("PK-20261130-022")).thenReturn(Optional.empty());

        PhieuKhamQuayThuocDto view = quayThuocService.buildChiTietPhieuKham(pk);

        assertTrue(view.getChiPhi().isThieuDonGia());
        assertFalse(view.isChoPhepThanhToan());
        assertTrue(view.getCanhBaoTrangThai().contains("UC14-1b"));
    }

    // =========================================================================
    // GIAI ĐOẠN 2 & 3: UC14 THANH TOÁN (M06a -> M07 BM5)
    // =========================================================================

    @Test
    @DisplayName("UC14 (có đơn): Lưu HoaDon 'Đã thanh toán' + NgayThanhToan, chuyển 'Chờ phát thuốc', ghi Audit Log & trả BM5 mở khóa")
    void testXacNhanThanhToanCoDonThuoc() {
        PhieuKham pk = createSamplePhieuKham("PK-20270102-001", AppConstants.DON_CHO_THANH_TOAN);
        LoaiBaoHiem bh1 = createLoaiBH("BH1", "Loại 1", "50.00", "500000");
        TheBaoHiem card = createCard(pk.getBenhNhan(), "THE001", bh1);
        // Thuốc đơn giá lẻ 1501đ x 1 = 1501 -> T = 151.501 -> 50% = 75.750,5 -> HALF_UP = 75.751 -> Thực thu = 75.750
        Thuoc t = new Thuoc();
        t.setMaThuoc("T001");
        t.setTenThuoc("Paracetamol 500mg");
        t.setDonViTinh("Viên");
        t.setSoLuongTon(200);
        ChiTietDonThuoc ct = new ChiTietDonThuoc();
        ct.setMaCTDonThuoc(1);
        ct.setPhieuKham(pk);
        ct.setThuoc(t);
        ct.setTongSoLuong(1);
        ct.setLieuSang(new BigDecimal("0.5"));
        ct.setLieuTrua(BigDecimal.ZERO);
        ct.setLieuChieu(new BigDecimal("0.5"));
        ct.setLieuToi(BigDecimal.ZERO);
        ct.setThoiDiemUong(AppConstants.UONG_SAU_AN);
        ct.setDonGiaTaiThoiDiem(new BigDecimal("1501"));

        TaiKhoanNhanVien nv = new TaiKhoanNhanVien();
        nv.setMaNhanVien("NV003");
        nv.setHoTen("Lê Thị Thu Ngân");

        when(phieuKhamRepository.findByIdForUpdate("PK-20270102-001")).thenReturn(Optional.of(pk));
        when(phieuKhamRepository.findDetailByMaPhieuKhamIgnoreCase("PK-20270102-001")).thenReturn(Optional.of(pk));
        when(hoaDonRepository.findDetailByMaPhieuKham("PK-20270102-001")).thenReturn(Optional.empty());
        when(chiTietDonThuocRepository.findByMaPhieuKhamWithThuoc("PK-20270102-001")).thenReturn(List.of(ct));
        when(theBaoHiemRepository.findByMaBenhNhanPrioritizingActive("BN001", AppConstants.THE_DANG_HIEU_LUC))
                .thenReturn(List.of(card));
        when(hoaDonRepository.findMaHoaDonByPrefixOrderByDesc(anyString(), any(Pageable.class))).thenReturn(List.of());
        when(taiKhoanNhanVienRepository.getReferenceById("NV003")).thenReturn(nv);
        when(hoaDonRepository.save(any(HoaDon.class))).thenAnswer(inv -> inv.getArgument(0));
        when(phieuKhamRepository.save(any(PhieuKham.class))).thenAnswer(inv -> inv.getArgument(0));

        KetQuaThaoTacQuayThuocDto res = quayThuocService.xacNhanThanhToan("PK-20270102-001", "NV003");

        assertTrue(res.isThanhCong());
        assertEquals(AppConstants.DON_CHO_PHAT_THUOC, pk.getTrangThaiDon());

        ArgumentCaptor<HoaDon> hdCaptor = ArgumentCaptor.forClass(HoaDon.class);
        verify(hoaDonRepository).save(hdCaptor.capture());
        HoaDon savedHd = hdCaptor.getValue();
        assertEquals(AppConstants.HD_DA_THANH_TOAN, savedHd.getTrangThai());
        assertNotNull(savedHd.getNgayThanhToan());
        assertEquals(new BigDecimal("151501"), savedHd.getTongChiPhi());
        assertEquals(new BigDecimal("75751"), savedHd.getTienBHChiTra());
        assertEquals(new BigDecimal("75750"), savedHd.getTienBNThucThu());

        // BR20 Audit Log được gọi trong cùng Transaction
        verify(auditLogService, times(1)).logUc14ThanhToan(eq("NV003"), eq(savedHd.getMaHoaDon()), isNull(), anyMap(), anyString());

        // M07 BM5: Nhánh có đơn -> nút "Đóng & Mở khóa phát thuốc"
        HoaDonBm5Dto bm5 = res.getHoaDonBm5();
        assertNotNull(bm5);
        assertTrue(bm5.isCoDonThuoc());
        assertTrue(bm5.isMoKhoaPhatThuoc());
        assertEquals("Đóng & Mở khóa phát thuốc", bm5.getNutDongText());
        assertEquals(1, bm5.getDanhSachThuoc().size());
    }

    @Test
    @DisplayName("UC14 Alt 1a (không có đơn): Chỉ tính tiền khám, giữ 'Không có đơn' & M07 đổi nút thành 'Đóng'")
    void testXacNhanThanhToanKhongCoDonAlt1a() {
        PhieuKham pk = createSamplePhieuKham("PK-20270102-002", AppConstants.DON_KHONG_CO_DON);
        LoaiBaoHiem kbh = createLoaiBH("KBH", "Không bảo hiểm", "0.00", "0");
        TheBaoHiem card = createCard(pk.getBenhNhan(), "THE003", kbh);
        TaiKhoanNhanVien nv = new TaiKhoanNhanVien();
        nv.setMaNhanVien("NV003");
        nv.setHoTen("Lê Thị Thu Ngân");

        when(phieuKhamRepository.findByIdForUpdate("PK-20270102-002")).thenReturn(Optional.of(pk));
        when(phieuKhamRepository.findDetailByMaPhieuKhamIgnoreCase("PK-20270102-002")).thenReturn(Optional.of(pk));
        when(hoaDonRepository.findDetailByMaPhieuKham("PK-20270102-002")).thenReturn(Optional.empty());
        when(chiTietDonThuocRepository.findByMaPhieuKhamWithThuoc("PK-20270102-002")).thenReturn(List.of());
        when(theBaoHiemRepository.findByMaBenhNhanPrioritizingActive("BN001", AppConstants.THE_DANG_HIEU_LUC))
                .thenReturn(List.of(card));
        when(hoaDonRepository.findMaHoaDonByPrefixOrderByDesc(anyString(), any(Pageable.class))).thenReturn(List.of());
        when(taiKhoanNhanVienRepository.getReferenceById("NV003")).thenReturn(nv);
        when(hoaDonRepository.save(any(HoaDon.class))).thenAnswer(inv -> inv.getArgument(0));
        when(phieuKhamRepository.save(any(PhieuKham.class))).thenAnswer(inv -> inv.getArgument(0));

        KetQuaThaoTacQuayThuocDto res = quayThuocService.xacNhanThanhToan("PK-20270102-002", "NV003");

        assertTrue(res.isThanhCong());
        assertEquals(AppConstants.DON_KHONG_CO_DON, pk.getTrangThaiDon());
        HoaDonBm5Dto bm5 = res.getHoaDonBm5();
        assertFalse(bm5.isCoDonThuoc());
        assertFalse(bm5.isMoKhoaPhatThuoc());
        assertEquals(BigDecimal.ZERO, bm5.getTienThuoc());
        assertEquals(new BigDecimal("150000"), bm5.getTienBNThucThu());
        assertEquals("Đóng", bm5.getNutDongText());
    }

    @Test
    @DisplayName("M07 In lại hóa đơn BM5 từ M06b: trả về inLai=true và nút 'Đóng'")
    void testLayHoaDonBm5InLai() {
        PhieuKham pk = createSamplePhieuKham("PK-20261130-018", AppConstants.DON_CHO_PHAT_THUOC);
        LoaiBaoHiem l2 = createLoaiBH("BH2", "Bảo hiểm Loại 2", "80.00", "1000000");
        TheBaoHiem card = createCard(pk.getBenhNhan(), "BH-2026-00412", l2);
        HoaDon hd = createPaidInvoice("HD-20261130-018", pk, l2, "150000", "250000", "400000", "320000", "80000");

        when(phieuKhamRepository.findDetailByMaPhieuKhamIgnoreCase("PK-20261130-018")).thenReturn(Optional.of(pk));
        when(hoaDonRepository.findDetailByMaPhieuKham("PK-20261130-018")).thenReturn(Optional.of(hd));
        when(chiTietDonThuocRepository.findByMaPhieuKhamWithThuoc("PK-20261130-018")).thenReturn(createSamplePrescription(pk));
        when(theBaoHiemRepository.findByMaBenhNhanPrioritizingActive("BN001", AppConstants.THE_DANG_HIEU_LUC))
                .thenReturn(List.of(card));

        HoaDonBm5Dto bm5 = quayThuocService.layHoaDonBm5("PK-20261130-018");
        assertTrue(bm5.isInLai());
        assertEquals("Đóng", bm5.getNutDongText());
        assertEquals("HD-20261130-018", bm5.getMaHoaDon());
    }

    // =========================================================================
    // GIAI ĐOẠN 2 & 3: UC15 CẤP PHÁT THUỐC TRỪ KHO 1 LẦN (BR10, BR18, BR19)
    // =========================================================================

    @Test
    @DisplayName("UC15 BR10: Khóa cứng phát thuốc khi hóa đơn chưa thanh toán")
    void testPhatThuocBiChanKhiChuaThanhToanBR10() {
        PhieuKham pk = createSamplePhieuKham("PK-20270102-003", AppConstants.DON_CHO_THANH_TOAN);
        when(phieuKhamRepository.findDetailByMaPhieuKhamIgnoreCase("PK-20270102-003")).thenReturn(Optional.of(pk));
        when(hoaDonRepository.findDetailByMaPhieuKham("PK-20270102-003")).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class,
                () -> quayThuocService.xacNhanPhatThuoc("PK-20270102-003", "NV003"));
        assertEquals("BR10_UNPAID", ex.getErrorCode());
    }

    @Test
    @DisplayName("UC15 BR19 Ex 2b: Khóa cứng phát thuốc khi đơn đang 'Tạm dừng xác nhận'")
    void testPhatThuocBiChanKhiTamDungBR19() {
        PhieuKham pk = createSamplePhieuKham("PK-20270102-004", AppConstants.DON_TAM_DUNG_XAC_NHAN);
        LoaiBaoHiem l1 = createLoaiBH("BH1", "Loại 1", "50.00", "500000");
        HoaDon hd = createPaidInvoice("HD-20270102-004", pk, l1, "150000", "250000", "400000", "200000", "200000");

        when(phieuKhamRepository.findDetailByMaPhieuKhamIgnoreCase("PK-20270102-004")).thenReturn(Optional.of(pk));
        when(hoaDonRepository.findDetailByMaPhieuKham("PK-20270102-004")).thenReturn(Optional.of(hd));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> quayThuocService.xacNhanPhatThuoc("PK-20270102-004", "NV003"));
        assertEquals("BR19_SUSPENDED", ex.getErrorCode());
    }

    @Test
    @DisplayName("UC15-3a: Thiếu tồn kho thuốc phải chặn cấp phát và báo rõ tên thuốc thiếu")
    void testPhatThuocThieuTonKhoUc15_3a() {
        PhieuKham pk = createSamplePhieuKham("PK-20270102-005", AppConstants.DON_CHO_PHAT_THUOC);
        LoaiBaoHiem l1 = createLoaiBH("BH1", "Loại 1", "50.00", "500000");
        HoaDon hd = createPaidInvoice("HD-20270102-005", pk, l1, "150000", "13000", "163000", "81500", "81500");

        Thuoc outOfStock = new Thuoc();
        outOfStock.setMaThuoc("T004");
        outOfStock.setTenThuoc("Natri clorid 0,9%");
        outOfStock.setDonViTinh("Chai");
        outOfStock.setSoLuongTon(0);

        ChiTietDonThuoc ct = new ChiTietDonThuoc();
        ct.setPhieuKham(pk);
        ct.setThuoc(outOfStock);
        ct.setTongSoLuong(2);
        ct.setDonGiaTaiThoiDiem(new BigDecimal("6500"));

        when(phieuKhamRepository.findDetailByMaPhieuKhamIgnoreCase("PK-20270102-005")).thenReturn(Optional.of(pk));
        when(hoaDonRepository.findDetailByMaPhieuKham("PK-20270102-005")).thenReturn(Optional.of(hd));
        when(chiTietDonThuocRepository.findByMaPhieuKhamWithThuoc("PK-20270102-005")).thenReturn(List.of(ct));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> quayThuocService.xacNhanPhatThuoc("PK-20270102-005", "NV003"));
        assertEquals("UC15_INSUFFICIENT_STOCK", ex.getErrorCode());
        assertTrue(ex.getMessage().contains("Natri clorid 0,9%"));
    }

    @Test
    @DisplayName("UC15 BR18: Trừ tồn kho đúng 1 lần, cập nhật 'Đã phát thuốc', ghi Audit Log & chặn phát lần 2")
    void testPhatThuocTruKhoDungMotLanBR18() {
        PhieuKham pk = createSamplePhieuKham("PK-20270102-007", AppConstants.DON_CHO_PHAT_THUOC);
        LoaiBaoHiem l2 = createLoaiBH("BH2", "Loại 2", "80.00", "1000000");
        TheBaoHiem card = createCard(pk.getBenhNhan(), "THE002", l2);
        HoaDon hd = createPaidInvoice("HD-20270102-007", pk, l2, "150000", "250000", "400000", "320000", "80000");
        List<ChiTietDonThuoc> items = createSamplePrescription(pk);
        Thuoc t1 = items.get(0).getThuoc(); // tồn 420, kê 10 -> còn 410
        Thuoc t2 = items.get(1).getThuoc(); // tồn 285, kê 14 -> còn 271

        TaiKhoanNhanVien nv = new TaiKhoanNhanVien();
        nv.setMaNhanVien("NV003");
        nv.setHoTen("Lê Thị Thu Ngân");

        when(phieuKhamRepository.findDetailByMaPhieuKhamIgnoreCase("PK-20270102-007")).thenReturn(Optional.of(pk));
        when(phieuKhamRepository.findByIdForUpdate("PK-20270102-007")).thenReturn(Optional.of(pk));
        when(hoaDonRepository.findDetailByMaPhieuKham("PK-20270102-007")).thenReturn(Optional.of(hd));
        when(chiTietDonThuocRepository.findByMaPhieuKhamWithThuoc("PK-20270102-007")).thenReturn(items);
        when(thuocRepository.findAllByIdInForUpdate(anyCollection())).thenReturn(List.of(t1, t2));
        when(taiKhoanNhanVienRepository.getReferenceById("NV003")).thenReturn(nv);
        when(theBaoHiemRepository.findByMaBenhNhanPrioritizingActive("BN001", AppConstants.THE_DANG_HIEU_LUC))
                .thenReturn(List.of(card));

        // Lần 1: thành công & trừ tồn kho đúng 1 lần
        KetQuaThaoTacQuayThuocDto res = quayThuocService.xacNhanPhatThuoc("PK-20270102-007", "NV003");
        assertTrue(res.isThanhCong());
        assertEquals(410, t1.getSoLuongTon());
        assertEquals(271, t2.getSoLuongTon());
        assertEquals(AppConstants.DON_DA_PHAT_THUOC, pk.getTrangThaiDon());
        assertNotNull(pk.getThoiGianPhatThuoc());
        verify(auditLogService, times(1)).logUc15PhatThuoc(eq("NV003"), eq("PK-20270102-007"), anyMap(), anyMap(), anyString());

        // Lần 2: bị chặn ngay, tồn kho giữ nguyên không bị trừ lần 2
        BusinessException ex2 = assertThrows(BusinessException.class,
                () -> quayThuocService.xacNhanPhatThuoc("PK-20270102-007", "NV003"));
        assertEquals("BR18_ALREADY_DISPENSED", ex2.getErrorCode());
        assertEquals(410, t1.getSoLuongTon());
        assertEquals(271, t2.getSoLuongTon());
    }

    @Test
    @DisplayName("UC15 BR19: Báo đơn bất thường chuyển 'Tạm dừng xác nhận', lưu lý do & ghi Audit Log")
    void testBaoDonBatThuongBR19() {
        PhieuKham pk = createSamplePhieuKham("PK-20270102-008", AppConstants.DON_CHO_PHAT_THUOC);
        LoaiBaoHiem l1 = createLoaiBH("BH1", "Loại 1", "50.00", "500000");
        TheBaoHiem card = createCard(pk.getBenhNhan(), "THE001", l1);
        HoaDon hd = createPaidInvoice("HD-20270102-008", pk, l1, "150000", "250000", "400000", "200000", "200000");
        List<ChiTietDonThuoc> items = createSamplePrescription(pk);

        when(phieuKhamRepository.findDetailByMaPhieuKhamIgnoreCase("PK-20270102-008")).thenReturn(Optional.of(pk));
        when(phieuKhamRepository.findByIdForUpdate("PK-20270102-008")).thenReturn(Optional.of(pk));
        when(hoaDonRepository.findDetailByMaPhieuKham("PK-20270102-008")).thenReturn(Optional.of(hd));
        when(chiTietDonThuocRepository.findByMaPhieuKhamWithThuoc("PK-20270102-008")).thenReturn(items);
        when(theBaoHiemRepository.findByMaBenhNhanPrioritizingActive("BN001", AppConstants.THE_DANG_HIEU_LUC))
                .thenReturn(List.of(card));

        // Thiếu lý do -> bị từ chối
        assertThrows(BusinessException.class,
                () -> quayThuocService.baoDonBatThuong("PK-20270102-008", "   ", "NV003"));

        // Có lý do -> chuyển 'Tạm dừng xác nhận' + ghi Audit Log BR20
        KetQuaThaoTacQuayThuocDto res = quayThuocService.baoDonBatThuong(
                "PK-20270102-008", "Liều Amoxicillin cao bất thường cho trẻ nhỏ", "NV003");
        assertTrue(res.isThanhCong());
        assertEquals(AppConstants.DON_TAM_DUNG_XAC_NHAN, pk.getTrangThaiDon());
        assertEquals("Liều Amoxicillin cao bất thường cho trẻ nhỏ", pk.getLyDoBatThuong());
        assertTrue(res.getPhieu().isTamDungBatThuong());
        assertFalse(res.getPhieu().isChoPhepPhatThuoc());
        verify(auditLogService, times(1)).logUc15BaoDonBatThuong(
                eq("NV003"), eq("PK-20270102-008"), anyMap(), anyMap(), eq("Liều Amoxicillin cao bất thường cho trẻ nhỏ"));
    }

    // --- Helper builders ---
    private PhieuKham createSamplePhieuKham(String maPk, String trangThaiDon) {
        BenhNhan bn = new BenhNhan();
        bn.setMaBenhNhan("BN001");
        bn.setHoTen("Nguyễn Văn A");
        bn.setSdtBenhNhan("0901234567");

        ChuyenKhoa ck = new ChuyenKhoa();
        ck.setMaChuyenKhoa("NOI");
        ck.setTenChuyenKhoa("Nội tổng quát");
        ck.setDonGiaKham(new BigDecimal("150000"));

        BacSi bs = new BacSi();
        bs.setMaBacSi("BS01");
        bs.setTrinhDo("ThS. BS");
        bs.setHoTen("Lê Thị Hương");

        PhieuKham pk = new PhieuKham();
        pk.setMaPhieuKham(maPk);
        pk.setBenhNhan(bn);
        pk.setChuyenKhoa(ck);
        pk.setBacSi(bs);
        pk.setNgayGioKham(LocalDateTime.of(2026, 11, 30, 8, 35));
        pk.setChanDoan("Viêm họng cấp");
        pk.setDonGiaKhamTaiThoiDiem(new BigDecimal("150000"));
        pk.setTrangThaiDon(trangThaiDon);
        return pk;
    }

    private LoaiBaoHiem createLoaiBH(String ma, String ten, String tyLe, String mucToiDa) {
        LoaiBaoHiem lbh = new LoaiBaoHiem();
        lbh.setMaLoaiBH(ma);
        lbh.setTenLoaiBH(ten);
        lbh.setTyLeChiTra(new BigDecimal(tyLe));
        lbh.setMucToiDa(new BigDecimal(mucToiDa));
        return lbh;
    }

    private TheBaoHiem createCard(BenhNhan bn, String maThe, LoaiBaoHiem lbh) {
        TheBaoHiem card = new TheBaoHiem();
        card.setMaTheTu(maThe);
        card.setBenhNhan(bn);
        card.setLoaiBaoHiem(lbh);
        card.setTrangThai(AppConstants.TrangThaiTheBH.DANG_HIEU_LUC);
        card.setNgayCap(LocalDate.now().minusMonths(6));
        card.setNgayHetHan(LocalDate.now().plusYears(1));
        return card;
    }

    private HoaDon createPaidInvoice(
            String maHd, PhieuKham pk, LoaiBaoHiem lbh,
            String kham, String thuoc, String tong, String bh, String thuc) {
        TaiKhoanNhanVien nv = new TaiKhoanNhanVien();
        nv.setMaNhanVien("NV003");
        nv.setHoTen("Lê Thị Mai");

        HoaDon hd = new HoaDon();
        hd.setMaHoaDon(maHd);
        hd.setPhieuKham(pk);
        hd.setNhanVienThuNgan(nv);
        hd.setTrangThai(AppConstants.TrangThaiHoaDon.DA_THANH_TOAN);
        hd.setNgayThanhToan(LocalDateTime.of(2026, 11, 30, 8, 42));
        hd.setTienKham(new BigDecimal(kham));
        hd.setTienThuoc(new BigDecimal(thuoc));
        hd.setTongChiPhi(new BigDecimal(tong));
        hd.setLoaiBaoHiem(lbh);
        hd.setTyLeChiTraApDung(lbh.getTyLeChiTra());
        hd.setMucToiDaApDung(lbh.getMucToiDa());
        hd.setTienBHChiTra(new BigDecimal(bh));
        hd.setTienBNThucThu(new BigDecimal(thuc));
        return hd;
    }

    private List<ChiTietDonThuoc> createSamplePrescription(PhieuKham pk) {
        Thuoc t1 = new Thuoc();
        t1.setMaThuoc("TH001");
        t1.setTenThuoc("Paracetamol 500mg");
        t1.setDonViTinh("Viên");
        t1.setSoLuongTon(420);

        ChiTietDonThuoc ct1 = new ChiTietDonThuoc();
        ct1.setMaCTDonThuoc(1);
        ct1.setPhieuKham(pk);
        ct1.setThuoc(t1);
        ct1.setTongSoLuong(10);
        ct1.setLieuSang(new BigDecimal("1.0"));
        ct1.setLieuTrua(BigDecimal.ZERO);
        ct1.setLieuChieu(new BigDecimal("1.0"));
        ct1.setLieuToi(BigDecimal.ZERO);
        ct1.setThoiDiemUong(AppConstants.ThoiDiemUong.SAU_KHI_AN);
        ct1.setDonGiaTaiThoiDiem(new BigDecimal("4000"));

        Thuoc t2 = new Thuoc();
        t2.setMaThuoc("TH002");
        t2.setTenThuoc("Amoxicillin 500mg");
        t2.setDonViTinh("Viên");
        t2.setSoLuongTon(285);

        ChiTietDonThuoc ct2 = new ChiTietDonThuoc();
        ct2.setMaCTDonThuoc(2);
        ct2.setPhieuKham(pk);
        ct2.setThuoc(t2);
        ct2.setTongSoLuong(14);
        ct2.setLieuSang(new BigDecimal("1.0"));
        ct2.setLieuTrua(BigDecimal.ZERO);
        ct2.setLieuChieu(new BigDecimal("1.0"));
        ct2.setLieuToi(BigDecimal.ZERO);
        ct2.setThoiDiemUong(AppConstants.ThoiDiemUong.SAU_KHI_AN);
        ct2.setDonGiaTaiThoiDiem(new BigDecimal("15000"));

        return List.of(ct1, ct2);
    }
}
