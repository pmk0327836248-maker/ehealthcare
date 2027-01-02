package com.ehealthcare.ehealthcare.dto.statistics;

import com.ehealthcare.ehealthcare.common.CurrencyFormatUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Một dòng chi tiết hóa đơn đã thanh toán dùng trong bảng đối soát M13 &amp; xuất Excel/PDF (UC17 - BR18).
 */
public class StatisticsInvoiceRowDto {

    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private String maHoaDon;
    private String maPhieuKham;
    private LocalDateTime ngayThanhToan;
    private String hoTenBenhNhan;
    private String tenChuyenKhoa;
    private String tenBacSi;
    private String tenLoaiBH;
    private BigDecimal tienKham = BigDecimal.ZERO;
    private BigDecimal tienThuoc = BigDecimal.ZERO;
    private BigDecimal tongChiPhi = BigDecimal.ZERO;
    private BigDecimal tienBHChiTra = BigDecimal.ZERO;
    private BigDecimal thucThu = BigDecimal.ZERO;
    private String tenThuNgan;

    public String getNgayThanhToanText() {
        return ngayThanhToan == null ? "" : ngayThanhToan.format(DT_FMT);
    }

    public String getTienKhamText() {
        return CurrencyFormatUtils.formatNumber(tienKham);
    }

    public String getTienThuocText() {
        return CurrencyFormatUtils.formatNumber(tienThuoc);
    }

    public String getTongChiPhiText() {
        return CurrencyFormatUtils.formatNumber(tongChiPhi);
    }

    public String getTienBHChiTraText() {
        return CurrencyFormatUtils.formatNumber(tienBHChiTra);
    }

    public String getThucThuText() {
        return CurrencyFormatUtils.formatNumber(thucThu);
    }

    // Getters & Setters
    public String getMaHoaDon() {
        return maHoaDon;
    }

    public void setMaHoaDon(String maHoaDon) {
        this.maHoaDon = maHoaDon;
    }

    public String getMaPhieuKham() {
        return maPhieuKham;
    }

    public void setMaPhieuKham(String maPhieuKham) {
        this.maPhieuKham = maPhieuKham;
    }

    public LocalDateTime getNgayThanhToan() {
        return ngayThanhToan;
    }

    public void setNgayThanhToan(LocalDateTime ngayThanhToan) {
        this.ngayThanhToan = ngayThanhToan;
    }

    public String getHoTenBenhNhan() {
        return hoTenBenhNhan;
    }

    public void setHoTenBenhNhan(String hoTenBenhNhan) {
        this.hoTenBenhNhan = hoTenBenhNhan;
    }

    public String getTenChuyenKhoa() {
        return tenChuyenKhoa;
    }

    public void setTenChuyenKhoa(String tenChuyenKhoa) {
        this.tenChuyenKhoa = tenChuyenKhoa;
    }

    public String getTenBacSi() {
        return tenBacSi;
    }

    public void setTenBacSi(String tenBacSi) {
        this.tenBacSi = tenBacSi;
    }

    public String getTenLoaiBH() {
        return tenLoaiBH;
    }

    public void setTenLoaiBH(String tenLoaiBH) {
        this.tenLoaiBH = tenLoaiBH;
    }

    public BigDecimal getTienKham() {
        return tienKham;
    }

    public void setTienKham(BigDecimal tienKham) {
        this.tienKham = tienKham;
    }

    public BigDecimal getTienThuoc() {
        return tienThuoc;
    }

    public void setTienThuoc(BigDecimal tienThuoc) {
        this.tienThuoc = tienThuoc;
    }

    public BigDecimal getTongChiPhi() {
        return tongChiPhi;
    }

    public void setTongChiPhi(BigDecimal tongChiPhi) {
        this.tongChiPhi = tongChiPhi;
    }

    public BigDecimal getTienBHChiTra() {
        return tienBHChiTra;
    }

    public void setTienBHChiTra(BigDecimal tienBHChiTra) {
        this.tienBHChiTra = tienBHChiTra;
    }

    public BigDecimal getThucThu() {
        return thucThu;
    }

    public void setThucThu(BigDecimal thucThu) {
        this.thucThu = thucThu;
    }

    public String getTenThuNgan() {
        return tenThuNgan;
    }

    public void setTenThuNgan(String tenThuNgan) {
        this.tenThuNgan = tenThuNgan;
    }
}
