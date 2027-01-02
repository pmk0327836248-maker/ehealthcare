package com.ehealthcare.ehealthcare.dto.statistics;

import com.ehealthcare.ehealthcare.common.CurrencyFormatUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Báo cáo tổng hợp M13 – Thống kê Doanh thu &amp; Lượt khám (UC17, BR18, NFR05).
 * Chứa đủ 5 KPI tổng quan, bảng theo Chuyên khoa, bảng theo Bác sĩ, chuỗi theo Ngày và danh sách hóa đơn đã thanh toán.
 */
public class StatisticsReportDto {

    private static final DateTimeFormatter DATE_VN = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DT_VN = DateTimeFormatter.ofPattern("HH:mm – dd/MM/yyyy");

    // Tham số lọc đã chuẩn hóa
    private String cheDoThoiGian; // RANGE | DAY | MONTH | YEAR
    private LocalDate tuNgay;
    private LocalDate denNgay;
    private String maChuyenKhoa;
    private String tenChuyenKhoaLoc;
    private String maBacSi;
    private String tenBacSiLoc;
    private LocalDateTime thoiDiemXuat = LocalDateTime.now();

    // 5 chỉ số KPI tổng quan (M13 - Hình 3.30)
    private long tongLuotKham;
    private BigDecimal tongTienKham = BigDecimal.ZERO;
    private BigDecimal tongTienThuoc = BigDecimal.ZERO;
    private BigDecimal tongChiPhi = BigDecimal.ZERO;
    private BigDecimal tongTienBHChiTra = BigDecimal.ZERO;
    private BigDecimal tongThucThu = BigDecimal.ZERO;

    // Dữ liệu chi tiết phục vụ bảng & biểu đồ cột chồng Chart.js
    private List<StatisticsGroupRowDto> theoChuyenKhoa = new ArrayList<>();
    private List<StatisticsGroupRowDto> theoBacSi = new ArrayList<>();
    private List<StatisticsGroupRowDto> theoNgay = new ArrayList<>();
    private List<StatisticsInvoiceRowDto> danhSachHoaDon = new ArrayList<>();

    public String getKyBaoCaoText() {
        if (tuNgay == null || denNgay == null) {
            return "";
        }
        if (tuNgay.equals(denNgay)) {
            return "Ngày " + tuNgay.format(DATE_VN);
        }
        return "Từ " + tuNgay.format(DATE_VN) + " đến " + denNgay.format(DATE_VN);
    }

    public String getThoiDiemXuatText() {
        return thoiDiemXuat == null ? "" : thoiDiemXuat.format(DT_VN);
    }

    public String getTongTienKhamText() {
        return CurrencyFormatUtils.formatVnd(tongTienKham);
    }

    public String getTongTienThuocText() {
        return CurrencyFormatUtils.formatVnd(tongTienThuoc);
    }

    public String getTongChiPhiText() {
        return CurrencyFormatUtils.formatVnd(tongChiPhi);
    }

    public String getTongTienBHChiTraText() {
        return CurrencyFormatUtils.formatVnd(tongTienBHChiTra);
    }

    public String getTongThucThuText() {
        return CurrencyFormatUtils.formatVnd(tongThucThu);
    }

    public String getTongTienKhamNumber() {
        return CurrencyFormatUtils.formatNumber(tongTienKham);
    }

    public String getTongTienThuocNumber() {
        return CurrencyFormatUtils.formatNumber(tongTienThuoc);
    }

    public String getTongChiPhiNumber() {
        return CurrencyFormatUtils.formatNumber(tongChiPhi);
    }

    public String getTongTienBHChiTraNumber() {
        return CurrencyFormatUtils.formatNumber(tongTienBHChiTra);
    }

    public String getTongThucThuNumber() {
        return CurrencyFormatUtils.formatNumber(tongThucThu);
    }

    // Getters & Setters
    public String getCheDoThoiGian() {
        return cheDoThoiGian;
    }

    public void setCheDoThoiGian(String cheDoThoiGian) {
        this.cheDoThoiGian = cheDoThoiGian;
    }

    public LocalDate getTuNgay() {
        return tuNgay;
    }

    public void setTuNgay(LocalDate tuNgay) {
        this.tuNgay = tuNgay;
    }

    public LocalDate getDenNgay() {
        return denNgay;
    }

    public void setDenNgay(LocalDate denNgay) {
        this.denNgay = denNgay;
    }

    public String getMaChuyenKhoa() {
        return maChuyenKhoa;
    }

    public void setMaChuyenKhoa(String maChuyenKhoa) {
        this.maChuyenKhoa = maChuyenKhoa;
    }

    public String getTenChuyenKhoaLoc() {
        return tenChuyenKhoaLoc;
    }

    public void setTenChuyenKhoaLoc(String tenChuyenKhoaLoc) {
        this.tenChuyenKhoaLoc = tenChuyenKhoaLoc;
    }

    public String getMaBacSi() {
        return maBacSi;
    }

    public void setMaBacSi(String maBacSi) {
        this.maBacSi = maBacSi;
    }

    public String getTenBacSiLoc() {
        return tenBacSiLoc;
    }

    public void setTenBacSiLoc(String tenBacSiLoc) {
        this.tenBacSiLoc = tenBacSiLoc;
    }

    public LocalDateTime getThoiDiemXuat() {
        return thoiDiemXuat;
    }

    public void setThoiDiemXuat(LocalDateTime thoiDiemXuat) {
        this.thoiDiemXuat = thoiDiemXuat;
    }

    public long getTongLuotKham() {
        return tongLuotKham;
    }

    public void setTongLuotKham(long tongLuotKham) {
        this.tongLuotKham = tongLuotKham;
    }

    public BigDecimal getTongTienKham() {
        return tongTienKham;
    }

    public void setTongTienKham(BigDecimal tongTienKham) {
        this.tongTienKham = tongTienKham;
    }

    public BigDecimal getTongTienThuoc() {
        return tongTienThuoc;
    }

    public void setTongTienThuoc(BigDecimal tongTienThuoc) {
        this.tongTienThuoc = tongTienThuoc;
    }

    public BigDecimal getTongChiPhi() {
        return tongChiPhi;
    }

    public void setTongChiPhi(BigDecimal tongChiPhi) {
        this.tongChiPhi = tongChiPhi;
    }

    public BigDecimal getTongTienBHChiTra() {
        return tongTienBHChiTra;
    }

    public void setTongTienBHChiTra(BigDecimal tongTienBHChiTra) {
        this.tongTienBHChiTra = tongTienBHChiTra;
    }

    public BigDecimal getTongThucThu() {
        return tongThucThu;
    }

    public void setTongThucThu(BigDecimal tongThucThu) {
        this.tongThucThu = tongThucThu;
    }

    public List<StatisticsGroupRowDto> getTheoChuyenKhoa() {
        return theoChuyenKhoa;
    }

    public void setTheoChuyenKhoa(List<StatisticsGroupRowDto> theoChuyenKhoa) {
        this.theoChuyenKhoa = theoChuyenKhoa;
    }

    public List<StatisticsGroupRowDto> getTheoBacSi() {
        return theoBacSi;
    }

    public void setTheoBacSi(List<StatisticsGroupRowDto> theoBacSi) {
        this.theoBacSi = theoBacSi;
    }

    public List<StatisticsGroupRowDto> getTheoNgay() {
        return theoNgay;
    }

    public void setTheoNgay(List<StatisticsGroupRowDto> theoNgay) {
        this.theoNgay = theoNgay;
    }

    public List<StatisticsInvoiceRowDto> getDanhSachHoaDon() {
        return danhSachHoaDon;
    }

    public void setDanhSachHoaDon(List<StatisticsInvoiceRowDto> danhSachHoaDon) {
        this.danhSachHoaDon = danhSachHoaDon;
    }
}
