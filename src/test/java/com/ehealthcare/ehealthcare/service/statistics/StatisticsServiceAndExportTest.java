package com.ehealthcare.ehealthcare.service.statistics;

import com.ehealthcare.ehealthcare.common.AppConstants;
import com.ehealthcare.ehealthcare.common.BusinessException;
import com.ehealthcare.ehealthcare.dto.statistics.StatisticsReportDto;
import com.ehealthcare.ehealthcare.entity.BacSi;
import com.ehealthcare.ehealthcare.entity.BenhNhan;
import com.ehealthcare.ehealthcare.entity.ChuyenKhoa;
import com.ehealthcare.ehealthcare.entity.HoaDon;
import com.ehealthcare.ehealthcare.entity.LoaiBaoHiem;
import com.ehealthcare.ehealthcare.entity.PhieuKham;
import com.ehealthcare.ehealthcare.entity.TaiKhoanNhanVien;
import com.ehealthcare.ehealthcare.repository.BacSiRepository;
import com.ehealthcare.ehealthcare.repository.ChuyenKhoaRepository;
import com.ehealthcare.ehealthcare.repository.HoaDonRepository;
import com.lowagie.text.pdf.PdfReader;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("UC17 (M13) - Kiểm thử thống kê doanh thu, chặn tuNgay > denNgay, BR18 và xuất Excel/PDF tiếng Việt")
class StatisticsServiceAndExportTest {

    @Mock
    private HoaDonRepository hoaDonRepository;
    @Mock
    private ChuyenKhoaRepository chuyenKhoaRepository;
    @Mock
    private BacSiRepository bacSiRepository;

    private StatisticsService statisticsService;
    private StatisticsExportService exportService;

    @BeforeEach
    void setUp() {
        statisticsService = new StatisticsService(hoaDonRepository, chuyenKhoaRepository, bacSiRepository);
        exportService = new StatisticsExportService();
    }

    @Test
    @DisplayName("Chặn tuyệt đối tuNgay > denNgay và không truy vấn CSDL")
    void testBlockInvalidDateRange() {
        LocalDate tu = LocalDate.of(2027, 1, 15);
        LocalDate den = LocalDate.of(2027, 1, 10);

        BusinessException ex = assertThrows(BusinessException.class, () ->
                statisticsService.buildReport("RANGE", tu, den, null, null, null, null, null));
        assertEquals("INVALID_DATE_RANGE", ex.getErrorCode());
        verifyNoInteractions(hoaDonRepository);
    }

    @Test
    @DisplayName("BR18 + 5 KPI + NFR05: Chỉ cộng hóa đơn 'Đã thanh toán' và đối khớp chính xác từng đồng")
    void testAggregateOnlyPaidInvoicesAndReconcile5Kpis() {
        HoaDon hd1 = buildInvoice("HD-20270102-001", "NOI", "Nội tổng quát", "BS001", "Nguyễn Minh An",
                "Đỗ Minh Khôi", "Loại 1", AppConstants.HD_DA_THANH_TOAN,
                LocalDateTime.of(2027, 1, 2, 8, 30), "120000", "80000", "100000", "100000");
        HoaDon hd2 = buildInvoice("HD-20270102-002", "TMH", "Tai Mũi Họng", "BS003", "Lê Quang Huy",
                "Vũ Ngọc Mai", "Loại 2", AppConstants.HD_DA_THANH_TOAN,
                LocalDateTime.of(2027, 1, 2, 9, 15), "150000", "250000", "320000", "80000");
        // Hóa đơn chưa thanh toán phải bị bỏ qua tuyệt đối theo BR18
        HoaDon unpaid = buildInvoice("HD-20270102-003", "NOI", "Nội tổng quát", "BS001", "Nguyễn Minh An",
                "Trần Hoàng Nam", "Không bảo hiểm", AppConstants.HD_CHUA_THANH_TOAN,
                LocalDateTime.of(2027, 1, 2, 10, 0), "120000", "50000", "0", "170000");

        when(hoaDonRepository.findPaidInvoicesForStatistics(
                eq(AppConstants.HD_DA_THANH_TOAN), any(), any(), isNull(), isNull()))
                .thenReturn(List.of(hd1, hd2, unpaid));

        StatisticsReportDto report = statisticsService.buildReport(
                "MONTH", null, null, null, "2027-01", null, null, null);

        assertEquals(LocalDate.of(2027, 1, 1), report.getTuNgay());
        assertEquals(LocalDate.of(2027, 1, 31), report.getDenNgay());

        // Đối khớp 5 KPI (chỉ tính hd1 + hd2, bỏ unpaid)
        assertEquals(2L, report.getTongLuotKham());
        assertEquals(new BigDecimal("270000"), report.getTongTienKham());
        assertEquals(new BigDecimal("330000"), report.getTongTienThuoc());
        assertEquals(new BigDecimal("600000"), report.getTongChiPhi());
        assertEquals(new BigDecimal("420000"), report.getTongTienBHChiTra());
        assertEquals(new BigDecimal("180000"), report.getTongThucThu());

        assertEquals(2, report.getTheoChuyenKhoa().size());
        assertEquals(2, report.getTheoBacSi().size());
        assertEquals(1, report.getTheoNgay().size());
        assertEquals(2, report.getDanhSachHoaDon().size());
    }

    @Test
    @DisplayName("Xuất Excel (.xlsx) & PDF (.pdf) giữ nguyên dấu tiếng Việt và đúng số liệu 5 KPI")
    void testExportExcelAndPdfVietnameseIntegrity() throws Exception {
        HoaDon hd = buildInvoice("HD-20270102-001", "NOI", "Nội tổng quát", "BS001", "Nguyễn Minh An",
                "Đỗ Minh Khôi", "Bảo hiểm Loại 1", AppConstants.HD_DA_THANH_TOAN,
                LocalDateTime.of(2027, 1, 2, 8, 45), "120000", "30000", "75000", "75000");

        when(hoaDonRepository.findPaidInvoicesForStatistics(
                eq(AppConstants.HD_DA_THANH_TOAN), any(), any(), isNull(), isNull()))
                .thenReturn(List.of(hd));

        StatisticsReportDto report = statisticsService.buildReport(
                "DAY", null, null, LocalDate.of(2027, 1, 2), null, null, null, null);

        // 1. Kiểm chứng Excel (.xlsx) bằng Apache POI đọc ngược lại
        byte[] xlsxBytes = exportService.exportExcel(report, "Phạm Minh Khoa");
        assertTrue(xlsxBytes.length > 2000);
        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(xlsxBytes))) {
            assertEquals(2, wb.getNumberOfSheets());
            assertEquals("Tổng hợp thống kê", wb.getSheetName(0));
            assertEquals("Chi tiết hóa đơn", wb.getSheetName(1));

            Sheet summary = wb.getSheetAt(0);
            String title = summary.getRow(0).getCell(0).getStringCellValue();
            assertTrue(title.contains("BÁO CÁO THỐNG KÊ DOANH THU & LƯỢT KHÁM"));
            // Dòng KPI (row index 6)
            assertEquals(1.0, summary.getRow(6).getCell(0).getNumericCellValue());
            assertEquals(120000.0, summary.getRow(6).getCell(1).getNumericCellValue());
            assertEquals(30000.0, summary.getRow(6).getCell(2).getNumericCellValue());
            assertEquals(75000.0, summary.getRow(6).getCell(5).getNumericCellValue());

            Sheet detail = wb.getSheetAt(1);
            assertEquals("Đỗ Minh Khôi", detail.getRow(2).getCell(4).getStringCellValue());
            assertEquals("Nội tổng quát", detail.getRow(2).getCell(5).getStringCellValue());
        }

        // 2. Kiểm chứng PDF (.pdf) bằng OpenPDF PdfReader (hợp lệ & có font nhúng Unicode)
        byte[] pdfBytes = exportService.exportPdf(report, "Phạm Minh Khoa");
        assertTrue(pdfBytes.length > 3000);
        assertEquals("%PDF-", new String(pdfBytes, 0, 5));
        try (PdfReader reader = new PdfReader(pdfBytes)) {
            assertTrue(reader.getNumberOfPages() >= 1);
        }
    }

    private HoaDon buildInvoice(
            String maHd, String maCk, String tenCk, String maBs, String tenBs,
            String tenBn, String tenBh, String trangThai, LocalDateTime paidAt,
            String kham, String thuoc, String bh, String thuc) {
        ChuyenKhoa ck = ChuyenKhoa.builder().maChuyenKhoa(maCk).tenChuyenKhoa(tenCk).donGiaKham(new BigDecimal(kham)).build();
        BacSi bs = BacSi.builder().maBacSi(maBs).trinhDo("BS. CKI").hoTen(tenBs).chuyenKhoa(ck).build();
        BenhNhan bn = BenhNhan.builder().maBenhNhan("BN001").hoTen(tenBn).build();
        PhieuKham pk = PhieuKham.builder()
                .maPhieuKham("PK-" + maHd.substring(3))
                .benhNhan(bn)
                .chuyenKhoa(ck)
                .bacSi(bs)
                .chanDoan("Viêm mũi họng cấp")
                .donGiaKhamTaiThoiDiem(new BigDecimal(kham))
                .trangThaiDon(AppConstants.DON_DA_PHAT_THUOC)
                .build();
        LoaiBaoHiem lbh = LoaiBaoHiem.builder().maLoaiBH("BH1").tenLoaiBH(tenBh).build();
        TaiKhoanNhanVien nv = TaiKhoanNhanVien.builder().maNhanVien("NV003").hoTen("Lê Thị Thu Ngân").build();

        BigDecimal k = new BigDecimal(kham);
        BigDecimal t = new BigDecimal(thuoc);
        return HoaDon.builder()
                .maHoaDon(maHd)
                .phieuKham(pk)
                .nhanVienThuNgan(nv)
                .ngayThanhToan(paidAt)
                .tienKham(k)
                .tienThuoc(t)
                .tongChiPhi(k.add(t))
                .loaiBaoHiem(lbh)
                .tyLeChiTraApDung(new BigDecimal("50.00"))
                .mucToiDaApDung(new BigDecimal("500000"))
                .tienBHChiTra(new BigDecimal(bh))
                .tienBNThucThu(new BigDecimal(thuc))
                .trangThai(trangThai)
                .build();
    }
}
