package com.ehealthcare.ehealthcare.service.statistics;

import com.ehealthcare.ehealthcare.common.CurrencyFormatUtils;
import com.ehealthcare.ehealthcare.dto.statistics.StatisticsGroupRowDto;
import com.ehealthcare.ehealthcare.dto.statistics.StatisticsInvoiceRowDto;
import com.ehealthcare.ehealthcare.dto.statistics.StatisticsReportDto;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataFormat;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Dịch vụ xuất báo cáo Thống kê M13 (UC17) sang Excel (.xlsx - Apache POI) và PDF (.pdf - OpenPDF).
 * Nhúng font TrueType Unicode ({@code BaseFont.IDENTITY_H, BaseFont.EMBEDDED}) bảo đảm
 * mở trên mọi máy Windows/macOS/Linux không bao giờ lỗi dấu tiếng Việt.
 */
@Service
public class StatisticsExportService {

    private static final String EMBEDDED_FALLBACK_FONT = "font-fallback/LiberationSans-Regular.ttf";

    // =========================================================================
    // 1. XUẤT EXCEL (.xlsx) — APACHE POI (poi-ooxml)
    // =========================================================================

    public byte[] exportExcel(StatisticsReportDto report, String nguoiLapBaoCao) {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ExcelStyles styles = new ExcelStyles(wb);

            buildSummarySheet(wb, styles, report, nguoiLapBaoCao);
            buildInvoiceDetailSheet(wb, styles, report);

            wb.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Không thể tạo tệp Excel báo cáo thống kê: " + ex.getMessage(), ex);
        }
    }

    private void buildSummarySheet(
            XSSFWorkbook wb, ExcelStyles s, StatisticsReportDto report, String nguoiLap) {
        Sheet sheet = wb.createSheet("Tổng hợp thống kê");
        int rowIdx = 0;

        // Tiêu đề báo cáo
        Row titleRow = sheet.createRow(rowIdx++);
        titleRow.setHeightInPoints(28);
        Cell titleCell = titleRow.createCell(0);
        titleCell.setCellValue("BỆNH VIỆN ĐA KHOA eHEALTHCARE — BÁO CÁO THỐNG KÊ DOANH THU & LƯỢT KHÁM (M13)");
        titleCell.setCellStyle(s.title);
        sheet.addMergedRegion(new CellRangeAddress(0, 0, 0, 7));

        Row metaRow1 = sheet.createRow(rowIdx++);
        metaRow1.createCell(0).setCellValue("Kỳ báo cáo: " + report.getKyBaoCaoText()
                + "   |   Chuyên khoa: " + report.getTenChuyenKhoaLoc()
                + "   |   Bác sĩ: " + report.getTenBacSiLoc());
        metaRow1.getCell(0).setCellStyle(s.meta);
        sheet.addMergedRegion(new CellRangeAddress(1, 1, 0, 7));

        Row metaRow2 = sheet.createRow(rowIdx++);
        metaRow2.createCell(0).setCellValue("Nguồn số liệu: Chỉ tính hóa đơn 'Đã thanh toán' (BR18)"
                + "   |   Người lập: " + (nguoiLap != null ? nguoiLap : "Nhân viên quản lý")
                + "   |   Thời điểm xuất: " + report.getThoiDiemXuatText());
        metaRow2.getCell(0).setCellStyle(s.meta);
        sheet.addMergedRegion(new CellRangeAddress(2, 2, 0, 7));

        rowIdx++; // dòng trống

        // Bảng 5 chỉ số KPI tổng quan
        Row kpiSection = sheet.createRow(rowIdx++);
        Cell kpiSecCell = kpiSection.createCell(0);
        kpiSecCell.setCellValue("I. CHỈ SỐ TỔNG QUAN (5 KPI)");
        kpiSecCell.setCellStyle(s.sectionTitle);
        sheet.addMergedRegion(new CellRangeAddress(rowIdx - 1, rowIdx - 1, 0, 5));

        String[] kpiHeaders = {"Tổng lượt khám", "Tiền khám (VNĐ)", "Tiền thuốc (VNĐ)",
                "Tổng chi phí T (VNĐ)", "BH chi trả B (VNĐ)", "Thực thu T-B (VNĐ)"};
        Row kpiHeaderRow = sheet.createRow(rowIdx++);
        kpiHeaderRow.setHeightInPoints(22);
        for (int i = 0; i < kpiHeaders.length; i++) {
            Cell c = kpiHeaderRow.createCell(i);
            c.setCellValue(kpiHeaders[i]);
            c.setCellStyle(s.header);
        }

        Row kpiValRow = sheet.createRow(rowIdx++);
        kpiValRow.setHeightInPoints(24);
        createNumericCell(kpiValRow, 0, report.getTongLuotKham(), s.totalCount);
        createMoneyCell(kpiValRow, 1, report.getTongTienKham(), s.totalMoney);
        createMoneyCell(kpiValRow, 2, report.getTongTienThuoc(), s.totalMoney);
        createMoneyCell(kpiValRow, 3, report.getTongChiPhi(), s.totalMoney);
        createMoneyCell(kpiValRow, 4, report.getTongTienBHChiTra(), s.totalMoney);
        createMoneyCell(kpiValRow, 5, report.getTongThucThu(), s.totalMoney);

        rowIdx++; // dòng trống

        // Bảng II: Tổng hợp theo Chuyên khoa
        rowIdx = writeGroupTableToExcel(
                sheet, s, rowIdx,
                "II. TỔNG HỢP DOANH THU & LƯỢT KHÁM THEO CHUYÊN KHOA",
                "Mã khoa", "Chuyên khoa",
                report.getTheoChuyenKhoa(), report
        );

        rowIdx++; // dòng trống

        // Bảng III: Tổng hợp theo Bác sĩ
        writeDoctorTableToExcel(
                sheet, s, rowIdx,
                "III. TỔNG HỢP DOANH THU & LƯỢT KHÁM THEO BÁC SĨ",
                report.getTheoBacSi(), report
        );

        int[] widths = {10, 26, 22, 14, 18, 18, 19, 18, 19};
        for (int i = 0; i < widths.length; i++) {
            sheet.setColumnWidth(i, widths[i] * 256);
        }
    }

    private int writeGroupTableToExcel(
            Sheet sheet, ExcelStyles s, int startRow,
            String sectionTitle, String codeCol, String nameCol,
            List<StatisticsGroupRowDto> rows, StatisticsReportDto report) {
        int r = startRow;
        Row secRow = sheet.createRow(r++);
        Cell secCell = secRow.createCell(0);
        secCell.setCellValue(sectionTitle);
        secCell.setCellStyle(s.sectionTitle);
        sheet.addMergedRegion(new CellRangeAddress(r - 1, r - 1, 0, 7));

        String[] headers = {"STT", codeCol, nameCol, "Lượt khám",
                "Tiền khám (VNĐ)", "Tiền thuốc (VNĐ)", "Tổng chi phí (VNĐ)", "BH chi trả (VNĐ)", "Thực thu (VNĐ)"};
        Row hRow = sheet.createRow(r++);
        hRow.setHeightInPoints(22);
        for (int i = 0; i < headers.length; i++) {
            Cell c = hRow.createCell(i);
            c.setCellValue(headers[i]);
            c.setCellStyle(s.header);
        }

        if (rows.isEmpty()) {
            Row empty = sheet.createRow(r++);
            Cell c = empty.createCell(0);
            c.setCellValue("Không có hóa đơn đã thanh toán trong khoảng thời gian đã chọn.");
            c.setCellStyle(s.textCenter);
            sheet.addMergedRegion(new CellRangeAddress(r - 1, r - 1, 0, 8));
        } else {
            int stt = 1;
            for (StatisticsGroupRowDto item : rows) {
                Row row = sheet.createRow(r++);
                createNumericCell(row, 0, stt++, s.count);
                createTextCell(row, 1, item.getMaNhom(), s.textCenter);
                createTextCell(row, 2, item.getTenNhom(), s.text);
                createNumericCell(row, 3, item.getSoLuotKham(), s.count);
                createMoneyCell(row, 4, item.getTienKham(), s.money);
                createMoneyCell(row, 5, item.getTienThuoc(), s.money);
                createMoneyCell(row, 6, item.getTongChiPhi(), s.money);
                createMoneyCell(row, 7, item.getTienBHChiTra(), s.money);
                createMoneyCell(row, 8, item.getThucThu(), s.money);
            }
        }

        Row totalRow = sheet.createRow(r++);
        totalRow.setHeightInPoints(22);
        createTextCell(totalRow, 0, "", s.totalLabel);
        createTextCell(totalRow, 1, "", s.totalLabel);
        createTextCell(totalRow, 2, "TỔNG CỘNG", s.totalLabel);
        createNumericCell(totalRow, 3, report.getTongLuotKham(), s.totalCount);
        createMoneyCell(totalRow, 4, report.getTongTienKham(), s.totalMoney);
        createMoneyCell(totalRow, 5, report.getTongTienThuoc(), s.totalMoney);
        createMoneyCell(totalRow, 6, report.getTongChiPhi(), s.totalMoney);
        createMoneyCell(totalRow, 7, report.getTongTienBHChiTra(), s.totalMoney);
        createMoneyCell(totalRow, 8, report.getTongThucThu(), s.totalMoney);
        return r;
    }

    private void writeDoctorTableToExcel(
            Sheet sheet, ExcelStyles s, int startRow,
            String sectionTitle,
            List<StatisticsGroupRowDto> rows, StatisticsReportDto report) {
        int r = startRow;
        Row secRow = sheet.createRow(r++);
        Cell secCell = secRow.createCell(0);
        secCell.setCellValue(sectionTitle);
        secCell.setCellStyle(s.sectionTitle);
        sheet.addMergedRegion(new CellRangeAddress(r - 1, r - 1, 0, 8));

        String[] headers = {"STT", "Bác sĩ", "Chuyên khoa", "Lượt khám",
                "Tiền khám (VNĐ)", "Tiền thuốc (VNĐ)", "Tổng chi phí (VNĐ)", "BH chi trả (VNĐ)", "Thực thu (VNĐ)"};
        Row hRow = sheet.createRow(r++);
        hRow.setHeightInPoints(22);
        for (int i = 0; i < headers.length; i++) {
            Cell c = hRow.createCell(i);
            c.setCellValue(headers[i]);
            c.setCellStyle(s.header);
        }

        if (rows.isEmpty()) {
            Row empty = sheet.createRow(r++);
            Cell c = empty.createCell(0);
            c.setCellValue("Không có dữ liệu bác sĩ trong kỳ thống kê.");
            c.setCellStyle(s.textCenter);
            sheet.addMergedRegion(new CellRangeAddress(r - 1, r - 1, 0, 8));
        } else {
            int stt = 1;
            for (StatisticsGroupRowDto item : rows) {
                Row row = sheet.createRow(r++);
                createNumericCell(row, 0, stt++, s.count);
                createTextCell(row, 1, item.getTenNhom(), s.text);
                createTextCell(row, 2, item.getThongTinPhu(), s.text);
                createNumericCell(row, 3, item.getSoLuotKham(), s.count);
                createMoneyCell(row, 4, item.getTienKham(), s.money);
                createMoneyCell(row, 5, item.getTienThuoc(), s.money);
                createMoneyCell(row, 6, item.getTongChiPhi(), s.money);
                createMoneyCell(row, 7, item.getTienBHChiTra(), s.money);
                createMoneyCell(row, 8, item.getThucThu(), s.money);
            }
        }

        Row totalRow = sheet.createRow(r++);
        totalRow.setHeightInPoints(22);
        createTextCell(totalRow, 0, "", s.totalLabel);
        createTextCell(totalRow, 1, "TỔNG CỘNG", s.totalLabel);
        createTextCell(totalRow, 2, "", s.totalLabel);
        createNumericCell(totalRow, 3, report.getTongLuotKham(), s.totalCount);
        createMoneyCell(totalRow, 4, report.getTongTienKham(), s.totalMoney);
        createMoneyCell(totalRow, 5, report.getTongTienThuoc(), s.totalMoney);
        createMoneyCell(totalRow, 6, report.getTongChiPhi(), s.totalMoney);
        createMoneyCell(totalRow, 7, report.getTongTienBHChiTra(), s.totalMoney);
        createMoneyCell(totalRow, 8, report.getTongThucThu(), s.totalMoney);
    }

    private void buildInvoiceDetailSheet(XSSFWorkbook wb, ExcelStyles s, StatisticsReportDto report) {
        Sheet sheet = wb.createSheet("Chi tiết hóa đơn");
        int r = 0;

        Row titleRow = sheet.createRow(r++);
        titleRow.setHeightInPoints(24);
        Cell tc = titleRow.createCell(0);
        tc.setCellValue("DANH SÁCH HÓA ĐƠN ĐÃ THANH TOÁN (" + report.getKyBaoCaoText() + ")");
        tc.setCellStyle(s.title);
        sheet.addMergedRegion(new CellRangeAddress(0, 0, 0, 11));

        String[] headers = {
                "STT", "Mã hóa đơn", "Mã phiếu khám", "Ngày thanh toán", "Bệnh nhân",
                "Chuyên khoa", "Bác sĩ", "Hình thức BH",
                "Tiền khám", "Tiền thuốc", "BH chi trả", "Thực thu"
        };
        Row hRow = sheet.createRow(r++);
        hRow.setHeightInPoints(22);
        for (int i = 0; i < headers.length; i++) {
            Cell c = hRow.createCell(i);
            c.setCellValue(headers[i]);
            c.setCellStyle(s.header);
        }

        int stt = 1;
        for (StatisticsInvoiceRowDto inv : report.getDanhSachHoaDon()) {
            Row row = sheet.createRow(r++);
            createNumericCell(row, 0, stt++, s.count);
            createTextCell(row, 1, inv.getMaHoaDon(), s.textCenter);
            createTextCell(row, 2, inv.getMaPhieuKham(), s.textCenter);
            createTextCell(row, 3, inv.getNgayThanhToanText(), s.textCenter);
            createTextCell(row, 4, inv.getHoTenBenhNhan(), s.text);
            createTextCell(row, 5, inv.getTenChuyenKhoa(), s.text);
            createTextCell(row, 6, inv.getTenBacSi(), s.text);
            createTextCell(row, 7, inv.getTenLoaiBH(), s.text);
            createMoneyCell(row, 8, inv.getTienKham(), s.money);
            createMoneyCell(row, 9, inv.getTienThuoc(), s.money);
            createMoneyCell(row, 10, inv.getTienBHChiTra(), s.money);
            createMoneyCell(row, 11, inv.getThucThu(), s.money);
        }

        Row totalRow = sheet.createRow(r);
        totalRow.setHeightInPoints(22);
        for (int i = 0; i < 8; i++) {
            createTextCell(totalRow, i, i == 4 ? "TỔNG CỘNG (" + report.getTongLuotKham() + " hóa đơn)" : "", s.totalLabel);
        }
        createMoneyCell(totalRow, 8, report.getTongTienKham(), s.totalMoney);
        createMoneyCell(totalRow, 9, report.getTongTienThuoc(), s.totalMoney);
        createMoneyCell(totalRow, 10, report.getTongTienBHChiTra(), s.totalMoney);
        createMoneyCell(totalRow, 11, report.getTongThucThu(), s.totalMoney);

        int[] widths = {6, 18, 19, 17, 22, 18, 22, 16, 15, 15, 15, 16};
        for (int i = 0; i < widths.length; i++) {
            sheet.setColumnWidth(i, widths[i] * 256);
        }
    }

    private void createTextCell(Row row, int col, String value, CellStyle style) {
        Cell cell = row.createCell(col);
        cell.setCellValue(value == null ? "" : value);
        cell.setCellStyle(style);
    }

    private void createNumericCell(Row row, int col, long value, CellStyle style) {
        Cell cell = row.createCell(col);
        cell.setCellValue(value);
        cell.setCellStyle(style);
    }

    private void createMoneyCell(Row row, int col, BigDecimal value, CellStyle style) {
        Cell cell = row.createCell(col);
        cell.setCellValue(value == null ? 0d : value.doubleValue());
        cell.setCellStyle(style);
    }

    private static final class ExcelStyles {
        final CellStyle title;
        final CellStyle meta;
        final CellStyle sectionTitle;
        final CellStyle header;
        final CellStyle text;
        final CellStyle textCenter;
        final CellStyle count;
        final CellStyle money;
        final CellStyle totalLabel;
        final CellStyle totalCount;
        final CellStyle totalMoney;

        ExcelStyles(XSSFWorkbook wb) {
            DataFormat fmt = wb.createDataFormat();
            short moneyFmt = fmt.getFormat("#,##0");

            XSSFFont fTitle = wb.createFont();
            fTitle.setFontName("Arial");
            fTitle.setFontHeightInPoints((short) 13);
            fTitle.setBold(true);
            fTitle.setColor(IndexedColors.DARK_BLUE.getIndex());

            XSSFFont fMeta = wb.createFont();
            fMeta.setFontName("Arial");
            fMeta.setFontHeightInPoints((short) 10);
            fMeta.setItalic(true);

            XSSFFont fSec = wb.createFont();
            fSec.setFontName("Arial");
            fSec.setFontHeightInPoints((short) 11);
            fSec.setBold(true);

            XSSFFont fHeader = wb.createFont();
            fHeader.setFontName("Arial");
            fHeader.setFontHeightInPoints((short) 10);
            fHeader.setBold(true);
            fHeader.setColor(IndexedColors.WHITE.getIndex());

            XSSFFont fBody = wb.createFont();
            fBody.setFontName("Arial");
            fBody.setFontHeightInPoints((short) 10);

            XSSFFont fBold = wb.createFont();
            fBold.setFontName("Arial");
            fBold.setFontHeightInPoints((short) 10);
            fBold.setBold(true);

            title = wb.createCellStyle();
            title.setFont(fTitle);
            title.setVerticalAlignment(VerticalAlignment.CENTER);

            meta = wb.createCellStyle();
            meta.setFont(fMeta);

            sectionTitle = wb.createCellStyle();
            sectionTitle.setFont(fSec);

            header = wb.createCellStyle();
            header.setFont(fHeader);
            header.setFillForegroundColor(IndexedColors.ROYAL_BLUE.getIndex());
            header.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            header.setAlignment(HorizontalAlignment.CENTER);
            header.setVerticalAlignment(VerticalAlignment.CENTER);
            setThinBorders(header);

            text = wb.createCellStyle();
            text.setFont(fBody);
            text.setVerticalAlignment(VerticalAlignment.CENTER);
            setThinBorders(text);

            textCenter = wb.createCellStyle();
            textCenter.setFont(fBody);
            textCenter.setAlignment(HorizontalAlignment.CENTER);
            textCenter.setVerticalAlignment(VerticalAlignment.CENTER);
            setThinBorders(textCenter);

            count = wb.createCellStyle();
            count.setFont(fBody);
            count.setAlignment(HorizontalAlignment.CENTER);
            count.setVerticalAlignment(VerticalAlignment.CENTER);
            count.setDataFormat(moneyFmt);
            setThinBorders(count);

            money = wb.createCellStyle();
            money.setFont(fBody);
            money.setAlignment(HorizontalAlignment.RIGHT);
            money.setVerticalAlignment(VerticalAlignment.CENTER);
            money.setDataFormat(moneyFmt);
            setThinBorders(money);

            totalLabel = wb.createCellStyle();
            totalLabel.setFont(fBold);
            totalLabel.setFillForegroundColor(IndexedColors.PALE_BLUE.getIndex());
            totalLabel.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            totalLabel.setVerticalAlignment(VerticalAlignment.CENTER);
            setThinBorders(totalLabel);

            totalCount = wb.createCellStyle();
            totalCount.setFont(fBold);
            totalCount.setFillForegroundColor(IndexedColors.PALE_BLUE.getIndex());
            totalCount.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            totalCount.setAlignment(HorizontalAlignment.CENTER);
            totalCount.setVerticalAlignment(VerticalAlignment.CENTER);
            totalCount.setDataFormat(moneyFmt);
            setThinBorders(totalCount);

            totalMoney = wb.createCellStyle();
            totalMoney.setFont(fBold);
            totalMoney.setFillForegroundColor(IndexedColors.PALE_BLUE.getIndex());
            totalMoney.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            totalMoney.setAlignment(HorizontalAlignment.RIGHT);
            totalMoney.setVerticalAlignment(VerticalAlignment.CENTER);
            totalMoney.setDataFormat(moneyFmt);
            setThinBorders(totalMoney);
        }

        private static void setThinBorders(CellStyle style) {
            style.setBorderTop(BorderStyle.THIN);
            style.setBorderBottom(BorderStyle.THIN);
            style.setBorderLeft(BorderStyle.THIN);
            style.setBorderRight(BorderStyle.THIN);
        }
    }

    // =========================================================================
    // 2. XUẤT PDF (.pdf) — OPENPDF + FONT UNICODE TIẾNG VIỆT NHÚNG (IDENTITY-H)
    // =========================================================================

    public byte[] exportPdf(StatisticsReportDto report, String nguoiLapBaoCao) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PdfUnicodeFonts fonts = loadVietnameseUnicodeFonts();
            Document document = new Document(PageSize.A4.rotate(), 28, 28, 26, 26);
            PdfWriter.getInstance(document, out);
            document.open();

            // Header bệnh viện
            Paragraph hospital = new Paragraph("BỆNH VIỆN ĐA KHOA eHEALTHCARE", fonts.hospital);
            hospital.setAlignment(Element.ALIGN_CENTER);
            document.add(hospital);

            Paragraph title = new Paragraph("BÁO CÁO THỐNG KÊ DOANH THU & LƯỢT KHÁM (M13)", fonts.title);
            title.setAlignment(Element.ALIGN_CENTER);
            title.setSpacingBefore(3);
            title.setSpacingAfter(6);
            document.add(title);

            Paragraph meta = new Paragraph(
                    "Kỳ báo cáo: " + report.getKyBaoCaoText()
                            + "   |   Chuyên khoa: " + report.getTenChuyenKhoaLoc()
                            + "   |   Bác sĩ: " + report.getTenBacSiLoc() + "\n"
                            + "Nguồn số liệu: Chỉ tính hóa đơn 'Đã thanh toán' (BR18)"
                            + "   |   Người lập: " + (nguoiLapBaoCao != null ? nguoiLapBaoCao : "Nhân viên quản lý")
                            + "   |   Thời điểm xuất: " + report.getThoiDiemXuatText(),
                    fonts.meta
            );
            meta.setAlignment(Element.ALIGN_CENTER);
            meta.setSpacingAfter(12);
            document.add(meta);

            // I. 5 KPI tổng quan
            document.add(sectionHeading("I. CHỈ SỐ TỔNG QUAN (5 KPI)", fonts));
            PdfPTable kpiTable = new PdfPTable(5);
            kpiTable.setWidthPercentage(100);
            kpiTable.setSpacingAfter(12);

            addKpiCell(kpiTable, "TỔNG LƯỢT KHÁM", report.getTongLuotKham() + " lượt", fonts, new Color(37, 99, 235));
            addKpiCell(kpiTable, "TIỀN KHÁM", report.getTongTienKhamText(), fonts, new Color(15, 23, 42));
            addKpiCell(kpiTable, "TIỀN THUỐC", report.getTongTienThuocText(), fonts, new Color(15, 23, 42));
            addKpiCell(kpiTable, "BH CHI TRẢ (B)", report.getTongTienBHChiTraText(), fonts, new Color(22, 163, 74));
            addKpiCell(kpiTable, "THỰC THU (T - B)", report.getTongThucThuText(), fonts, new Color(220, 38, 38));
            document.add(kpiTable);

            // II. Tổng hợp theo Chuyên khoa
            document.add(sectionHeading("II. TỔNG HỢP THEO CHUYÊN KHOA", fonts));
            document.add(buildPdfGroupTable(
                    new String[]{"STT", "Chuyên khoa", "Lượt khám", "Tiền khám (VNĐ)", "Tiền thuốc (VNĐ)",
                            "Tổng chi phí (VNĐ)", "BH chi trả (VNĐ)", "Thực thu (VNĐ)"},
                    new float[]{0.6f, 2.5f, 1.0f, 1.5f, 1.5f, 1.6f, 1.5f, 1.6f},
                    report.getTheoChuyenKhoa(),
                    false,
                    report,
                    fonts
            ));

            // III. Tổng hợp theo Bác sĩ
            document.add(sectionHeading("III. TỔNG HỢP THEO BÁC SĨ", fonts));
            document.add(buildPdfGroupTable(
                    new String[]{"STT", "Bác sĩ / Chuyên khoa", "Lượt khám", "Tiền khám (VNĐ)", "Tiền thuốc (VNĐ)",
                            "Tổng chi phí (VNĐ)", "BH chi trả (VNĐ)", "Thực thu (VNĐ)"},
                    new float[]{0.6f, 2.7f, 1.0f, 1.5f, 1.5f, 1.5f, 1.5f, 1.5f},
                    report.getTheoBacSi(),
                    true,
                    report,
                    fonts
            ));

            // IV. Danh sách hóa đơn đã thanh toán (nếu có)
            if (!report.getDanhSachHoaDon().isEmpty()) {
                document.add(sectionHeading("IV. CHI TIẾT HÓA ĐƠN ĐÃ THANH TOÁN (" + report.getDanhSachHoaDon().size() + " hóa đơn)", fonts));
                document.add(buildPdfInvoiceTable(report, fonts));
            }

            // Khối chữ ký cuối báo cáo
            PdfPTable signTable = new PdfPTable(2);
            signTable.setWidthPercentage(100);
            signTable.setSpacingBefore(16);
            signTable.setKeepTogether(true);

            PdfPCell leftSign = new PdfPCell();
            leftSign.setBorder(Rectangle.NO_BORDER);
            leftSign.setHorizontalAlignment(Element.ALIGN_CENTER);
            Paragraph pLeft = new Paragraph("NGƯỜI LẬP BÁO CÁO\n(Ký, ghi rõ họ tên)\n\n\n"
                    + (nguoiLapBaoCao != null ? nguoiLapBaoCao : ""), fonts.sign);
            pLeft.setAlignment(Element.ALIGN_CENTER);
            leftSign.addElement(pLeft);

            PdfPCell rightSign = new PdfPCell();
            rightSign.setBorder(Rectangle.NO_BORDER);
            rightSign.setHorizontalAlignment(Element.ALIGN_CENTER);
            Paragraph pRight = new Paragraph("BAN QUẢN LÝ PHÒNG KHÁM\n(Ký, đóng dấu xác nhận)\n\n\n", fonts.sign);
            pRight.setAlignment(Element.ALIGN_CENTER);
            rightSign.addElement(pRight);

            signTable.addCell(leftSign);
            signTable.addCell(rightSign);
            document.add(signTable);

            document.close();
            return out.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Không thể tạo tệp PDF báo cáo thống kê: " + ex.getMessage(), ex);
        }
    }

    private Paragraph sectionHeading(String text, PdfUnicodeFonts fonts) {
        Paragraph p = new Paragraph(text, fonts.section);
        p.setSpacingBefore(4);
        p.setSpacingAfter(6);
        return p;
    }

    private void addKpiCell(PdfPTable table, String label, String value, PdfUnicodeFonts fonts, Color accent) {
        PdfPCell cell = new PdfPCell();
        cell.setPadding(8);
        cell.setBorderColor(new Color(203, 213, 225));
        cell.setBackgroundColor(new Color(248, 250, 252));

        Paragraph pLabel = new Paragraph(label, fonts.kpiLabel);
        pLabel.setAlignment(Element.ALIGN_CENTER);
        Font valFont = new Font(fonts.boldBase, 11.5f, Font.BOLD, accent);
        Paragraph pVal = new Paragraph(value, valFont);
        pVal.setAlignment(Element.ALIGN_CENTER);
        pVal.setSpacingBefore(3);

        cell.addElement(pLabel);
        cell.addElement(pVal);
        table.addCell(cell);
    }

    private PdfPTable buildPdfGroupTable(
            String[] headers, float[] widths,
            List<StatisticsGroupRowDto> rows, boolean includeSubInfo,
            StatisticsReportDto report, PdfUnicodeFonts fonts) {
        PdfPTable table = new PdfPTable(widths);
        table.setWidthPercentage(100);
        table.setHeaderRows(1);
        table.setSpacingAfter(10);

        for (String h : headers) {
            table.addCell(pdfHeaderCell(h, fonts));
        }

        if (rows.isEmpty()) {
            PdfPCell empty = new PdfPCell(new Phrase("Không có hóa đơn đã thanh toán trong khoảng thời gian đã chọn.", fonts.body));
            empty.setColspan(headers.length);
            empty.setHorizontalAlignment(Element.ALIGN_CENTER);
            empty.setPadding(8);
            table.addCell(empty);
        } else {
            int stt = 1;
            for (StatisticsGroupRowDto item : rows) {
                String label = includeSubInfo && item.getThongTinPhu() != null && !item.getThongTinPhu().isBlank()
                        ? item.getTenNhom() + " (" + item.getThongTinPhu() + ")"
                        : item.getTenNhom();
                table.addCell(pdfDataCell(String.valueOf(stt++), Element.ALIGN_CENTER, fonts.body, false));
                table.addCell(pdfDataCell(label, Element.ALIGN_LEFT, fonts.body, false));
                table.addCell(pdfDataCell(String.valueOf(item.getSoLuotKham()), Element.ALIGN_CENTER, fonts.body, false));
                table.addCell(pdfDataCell(item.getTienKhamText(), Element.ALIGN_RIGHT, fonts.body, false));
                table.addCell(pdfDataCell(item.getTienThuocText(), Element.ALIGN_RIGHT, fonts.body, false));
                table.addCell(pdfDataCell(item.getTongChiPhiText(), Element.ALIGN_RIGHT, fonts.body, false));
                table.addCell(pdfDataCell(item.getTienBHChiTraText(), Element.ALIGN_RIGHT, fonts.body, false));
                table.addCell(pdfDataCell(item.getThucThuText(), Element.ALIGN_RIGHT, fonts.bold, false));
            }
        }

        table.addCell(pdfDataCell("", Element.ALIGN_CENTER, fonts.bold, true));
        table.addCell(pdfDataCell("TỔNG CỘNG", Element.ALIGN_LEFT, fonts.bold, true));
        table.addCell(pdfDataCell(String.valueOf(report.getTongLuotKham()), Element.ALIGN_CENTER, fonts.bold, true));
        table.addCell(pdfDataCell(report.getTongTienKhamNumber(), Element.ALIGN_RIGHT, fonts.bold, true));
        table.addCell(pdfDataCell(report.getTongTienThuocNumber(), Element.ALIGN_RIGHT, fonts.bold, true));
        table.addCell(pdfDataCell(report.getTongChiPhiNumber(), Element.ALIGN_RIGHT, fonts.bold, true));
        table.addCell(pdfDataCell(report.getTongTienBHChiTraNumber(), Element.ALIGN_RIGHT, fonts.bold, true));
        table.addCell(pdfDataCell(report.getTongThucThuNumber(), Element.ALIGN_RIGHT, fonts.bold, true));
        return table;
    }

    private PdfPTable buildPdfInvoiceTable(StatisticsReportDto report, PdfUnicodeFonts fonts) {
        float[] widths = {0.5f, 1.5f, 1.4f, 1.7f, 1.4f, 1.6f, 1.1f, 1.2f, 1.2f, 1.2f, 1.2f};
        PdfPTable table = new PdfPTable(widths);
        table.setWidthPercentage(100);
        table.setHeaderRows(1);
        table.setSpacingAfter(8);

        String[] headers = {"STT", "Mã HĐ", "Ngày TT", "Bệnh nhân", "Chuyên khoa", "Bác sĩ",
                "Loại BH", "Tiền khám", "Tiền thuốc", "BH trả", "Thực thu"};
        for (String h : headers) {
            table.addCell(pdfHeaderCell(h, fonts));
        }

        int stt = 1;
        for (StatisticsInvoiceRowDto inv : report.getDanhSachHoaDon()) {
            table.addCell(pdfDataCell(String.valueOf(stt++), Element.ALIGN_CENTER, fonts.small, false));
            table.addCell(pdfDataCell(inv.getMaHoaDon(), Element.ALIGN_CENTER, fonts.small, false));
            table.addCell(pdfDataCell(inv.getNgayThanhToanText(), Element.ALIGN_CENTER, fonts.small, false));
            table.addCell(pdfDataCell(inv.getHoTenBenhNhan(), Element.ALIGN_LEFT, fonts.small, false));
            table.addCell(pdfDataCell(inv.getTenChuyenKhoa(), Element.ALIGN_LEFT, fonts.small, false));
            table.addCell(pdfDataCell(inv.getTenBacSi(), Element.ALIGN_LEFT, fonts.small, false));
            table.addCell(pdfDataCell(inv.getTenLoaiBH(), Element.ALIGN_CENTER, fonts.small, false));
            table.addCell(pdfDataCell(inv.getTienKhamText(), Element.ALIGN_RIGHT, fonts.small, false));
            table.addCell(pdfDataCell(inv.getTienThuocText(), Element.ALIGN_RIGHT, fonts.small, false));
            table.addCell(pdfDataCell(inv.getTienBHChiTraText(), Element.ALIGN_RIGHT, fonts.small, false));
            table.addCell(pdfDataCell(inv.getThucThuText(), Element.ALIGN_RIGHT, fonts.smallBold, false));
        }

        PdfPCell totalMerged = new PdfPCell(new Phrase("TỔNG CỘNG (" + report.getTongLuotKham() + " hóa đơn)", fonts.smallBold));
        totalMerged.setColspan(7);
        totalMerged.setHorizontalAlignment(Element.ALIGN_RIGHT);
        totalMerged.setPadding(5);
        totalMerged.setBackgroundColor(new Color(239, 246, 255));
        table.addCell(totalMerged);
        table.addCell(pdfDataCell(CurrencyFormatUtils.formatNumber(report.getTongTienKham()), Element.ALIGN_RIGHT, fonts.smallBold, true));
        table.addCell(pdfDataCell(CurrencyFormatUtils.formatNumber(report.getTongTienThuoc()), Element.ALIGN_RIGHT, fonts.smallBold, true));
        table.addCell(pdfDataCell(CurrencyFormatUtils.formatNumber(report.getTongTienBHChiTra()), Element.ALIGN_RIGHT, fonts.smallBold, true));
        table.addCell(pdfDataCell(CurrencyFormatUtils.formatNumber(report.getTongThucThu()), Element.ALIGN_RIGHT, fonts.smallBold, true));
        return table;
    }

    private PdfPCell pdfHeaderCell(String text, PdfUnicodeFonts fonts) {
        PdfPCell cell = new PdfPCell(new Phrase(text, fonts.tableHeader));
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setBackgroundColor(new Color(30, 64, 175));
        cell.setBorderColor(new Color(30, 64, 175));
        cell.setPadding(6);
        return cell;
    }

    private PdfPCell pdfDataCell(String text, int align, Font font, boolean highlightTotal) {
        PdfPCell cell = new PdfPCell(new Phrase(text == null ? "" : text, font));
        cell.setHorizontalAlignment(align);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setPadding(5);
        cell.setBorderColor(new Color(203, 213, 225));
        if (highlightTotal) {
            cell.setBackgroundColor(new Color(239, 246, 255));
        }
        return cell;
    }

    /**
     * Nạp bộ font TrueType Unicode nhúng ({@code IDENTITY_H + EMBEDDED}) hỗ trợ 100% tiếng Việt có dấu.
     * Ưu tiên font Arial hệ thống (Windows) cho nét đậm thật; tự động fallback về
     * {@code font-fallback/LiberationSans-Regular.ttf} tích hợp sẵn trong OpenPDF JAR trên mọi hệ điều hành.
     */
    private PdfUnicodeFonts loadVietnameseUnicodeFonts() throws IOException {
        BaseFont regular = loadBaseFontFromCandidates(
                List.of("C:/Windows/Fonts/arial.ttf", "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"),
                EMBEDDED_FALLBACK_FONT
        );
        BaseFont bold = loadBaseFontFromCandidates(
                List.of("C:/Windows/Fonts/arialbd.ttf", "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"),
                EMBEDDED_FALLBACK_FONT
        );
        return new PdfUnicodeFonts(regular, bold);
    }

    private BaseFont loadBaseFontFromCandidates(List<String> systemPaths, String classpathFallback) throws IOException {
        for (String pathStr : systemPaths) {
            Path p = Path.of(pathStr);
            if (Files.isRegularFile(p)) {
                return BaseFont.createFont(p.toAbsolutePath().toString(), BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
            }
        }
        try (InputStream is = Thread.currentThread().getContextClassLoader().getResourceAsStream(classpathFallback)) {
            if (is == null) {
                throw new IOException("Không tìm thấy font Unicode nhúng: " + classpathFallback);
            }
            byte[] bytes = is.readAllBytes();
            return BaseFont.createFont(classpathFallback, BaseFont.IDENTITY_H, BaseFont.EMBEDDED, true, bytes, null);
        }
    }

    private static final class PdfUnicodeFonts {
        final BaseFont boldBase;
        final Font hospital;
        final Font title;
        final Font meta;
        final Font section;
        final Font kpiLabel;
        final Font tableHeader;
        final Font body;
        final Font bold;
        final Font small;
        final Font smallBold;
        final Font sign;

        PdfUnicodeFonts(BaseFont regular, BaseFont boldBase) {
            this.boldBase = boldBase;
            this.hospital = new Font(boldBase, 11, Font.BOLD, new Color(15, 23, 42));
            this.title = new Font(boldBase, 15, Font.BOLD, new Color(30, 64, 175));
            this.meta = new Font(regular, 9, Font.NORMAL, new Color(71, 85, 105));
            this.section = new Font(boldBase, 10.5f, Font.BOLD, new Color(15, 23, 42));
            this.kpiLabel = new Font(boldBase, 8, Font.BOLD, new Color(71, 85, 105));
            this.tableHeader = new Font(boldBase, 9, Font.BOLD, Color.WHITE);
            this.body = new Font(regular, 9, Font.NORMAL, new Color(15, 23, 42));
            this.bold = new Font(boldBase, 9, Font.BOLD, new Color(15, 23, 42));
            this.small = new Font(regular, 8, Font.NORMAL, new Color(15, 23, 42));
            this.smallBold = new Font(boldBase, 8, Font.BOLD, new Color(15, 23, 42));
            this.sign = new Font(regular, 9.5f, Font.NORMAL, new Color(15, 23, 42));
        }
    }
}
