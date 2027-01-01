package com.ehealthcare.ehealthcare.service.pharmacy;

import com.ehealthcare.ehealthcare.common.AppConstants;
import com.ehealthcare.ehealthcare.dto.pharmacy.ChiPhiTamTinhDto;
import com.ehealthcare.ehealthcare.dto.pharmacy.ChiTietThuocViewDto;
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
import com.ehealthcare.ehealthcare.repository.TheBaoHiemRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("QuayThuocService - Kiểm thử UC13, QĐ1, NFR05, BR10, BR19 và phân luồng M06a/b")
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

    private QuayThuocService quayThuocService;

    @BeforeEach
    void setUp() {
        quayThuocService = new QuayThuocService(
                phieuKhamRepository,
                chiTietDonThuocRepository,
                hoaDonRepository,
                theBaoHiemRepository,
                loaiBaoHiemRepository
        );
    }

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
    @DisplayName("UC13 + M06b (Alt 3a / Hình 3.38): Phiếu đã thanh toán & chờ phát thuốc -> mở thẳng M06b mở khóa phát thuốc")
    void testTraCuuDaThanhToanChoPhatMoM06b() {
        PhieuKham pk = createSamplePhieuKham("PK-20261130-018", AppConstants.TrangThaiDon.CHO_PHAT_THUOC);
        LoaiBaoHiem l2 = createLoaiBH("BH2", "Bảo hiểm Loại 2", "80.00", "1000000");
        TheBaoHiem card = createCard(pk.getBenhNhan(), "BH-2026-00412", l2);
        List<ChiTietDonThuoc> items = createSamplePrescription(pk);

        HoaDon hd = new HoaDon();
        hd.setMaHoaDon("HD-20261130-018");
        hd.setPhieuKham(pk);
        hd.setTrangThai(AppConstants.TrangThaiHoaDon.DA_THANH_TOAN);
        hd.setNgayThanhToan(LocalDateTime.of(2026, 11, 30, 8, 42));
        hd.setTienKham(new BigDecimal("150000"));
        hd.setTienThuoc(new BigDecimal("250000"));
        hd.setTongChiPhi(new BigDecimal("400000"));
        hd.setLoaiBaoHiem(l2);
        hd.setTyLeChiTraApDung(new BigDecimal("80.00"));
        hd.setMucToiDaApDung(new BigDecimal("1000000"));
        hd.setTienBHChiTra(new BigDecimal("320000"));
        hd.setTienBNThucThu(new BigDecimal("80000"));
        TaiKhoanNhanVien nv = new TaiKhoanNhanVien();
        nv.setHoTen("Lê Thị Mai");
        hd.setNhanVienThuNgan(nv);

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
    @DisplayName("NFR05 + QĐ1: Kiểm thử chính xác làm tròn HALF_UP (>= 0,5 đồng làm tròn lên) và áp trần trước khi làm tròn")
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
        assertNotNull(kq.getThongBaoLoi());
        assertTrue(kq.getThongBaoLoi().contains("Không tìm thấy"));
    }

    @Test
    @DisplayName("BR19: Đơn thuốc trạng thái 'Tạm dừng xác nhận' phải khóa nút cấp phát và hiển thị lý do")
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
        assertFalse(view.isChoPhepPhatThuoc());
        assertTrue(view.isDangKhoaPhatThuoc());
        assertEquals("Nghi ngờ sai liều Amoxicillin, chờ bác sĩ xác nhận lại", view.getLyDoBatThuong());
    }

    @Test
    @DisplayName("UC14-1b: Thiếu đơn giá khám hoặc đơn giá thuốc phải khóa thanh toán và cảnh báo quản lý")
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
        assertNotNull(view.getCanhBaoTrangThai());
        assertTrue(view.getCanhBaoTrangThai().contains("UC14-1b"));
    }

    @Test
    @DisplayName("UC13-2a: Phiếu đã thanh toán và đã phát thuốc -> cảnh báo hoàn tất, khóa thao tác")
    void testPhieuDaHoanTatCanhBaoUc13_2a() {
        PhieuKham pk = createSamplePhieuKham("PK-20261130-015", AppConstants.TrangThaiDon.DA_PHAT_THUOC);
        LoaiBaoHiem l1 = createLoaiBH("BH1", "Bảo hiểm Loại 1", "50.00", "500000");
        TheBaoHiem card = createCard(pk.getBenhNhan(), "BH-2026-00412", l1);
        List<ChiTietDonThuoc> items = createSamplePrescription(pk);

        HoaDon hd = new HoaDon();
        hd.setMaHoaDon("HD-20261130-015");
        hd.setPhieuKham(pk);
        hd.setTrangThai(AppConstants.TrangThaiHoaDon.DA_THANH_TOAN);
        hd.setNgayThanhToan(LocalDateTime.of(2026, 11, 30, 8, 5));
        hd.setTienKham(new BigDecimal("150000"));
        hd.setTienThuoc(new BigDecimal("250000"));
        hd.setTongChiPhi(new BigDecimal("400000"));
        hd.setLoaiBaoHiem(l1);
        hd.setTyLeChiTraApDung(new BigDecimal("50.00"));
        hd.setMucToiDaApDung(new BigDecimal("500000"));
        hd.setTienBHChiTra(new BigDecimal("200000"));
        hd.setTienBNThucThu(new BigDecimal("200000"));

        when(theBaoHiemRepository.findByMaBenhNhanPrioritizingActive("BN001", AppConstants.TrangThaiTheBH.DANG_HIEU_LUC))
                .thenReturn(List.of(card));
        when(chiTietDonThuocRepository.findByMaPhieuKhamWithThuoc("PK-20261130-015")).thenReturn(items);
        when(hoaDonRepository.findDetailByMaPhieuKham("PK-20261130-015")).thenReturn(Optional.of(hd));

        PhieuKhamQuayThuocDto view = quayThuocService.buildChiTietPhieuKham(pk);

        assertEquals(TrangThaiManHinh.DA_HOAN_TAT, view.getTrangThaiManHinh());
        assertTrue(view.isDaHoanTat());
        assertFalse(view.isChoPhepThanhToan());
        assertFalse(view.isChoPhepPhatThuoc());
        assertTrue(view.getCanhBaoTrangThai().contains("UC13-2a"));
    }

    private PhieuKham createSamplePhieuKham(String maPk, String trangThaiDon) {
        BenhNhan bn = new BenhNhan();
        bn.setMaBenhNhan("BN001");
        bn.setHoTen("Nguyễn Văn A");
        bn.setSdtBenhNhan("0901234567");

        ChuyenKhoa ck = new ChuyenKhoa();
        ck.setMaChuyenKhoa("CK01");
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
        card.setNgayCap(LocalDate.of(2026, 1, 1));
        card.setNgayHetHan(LocalDate.of(2027, 12, 31));
        return card;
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
