package com.ehealthcare.ehealthcare.dto.pharmacy;

import com.ehealthcare.ehealthcare.common.CurrencyFormatUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Bảng bóc tách chi phí tạm tính (hoặc đã đóng băng trên HoaDon) theo QĐ1, BR08, BR11-BR15, NFR05.
 */
public class ChiPhiTamTinhDto {

    private static final DateTimeFormatter PAID_TIME_FMT = DateTimeFormatter.ofPattern("HH:mm – dd/MM/yyyy");

    private BigDecimal tienKham = BigDecimal.ZERO;
    private BigDecimal tienThuoc = BigDecimal.ZERO;
    private BigDecimal tongChiPhi = BigDecimal.ZERO;

    private String maLoaiBH;
    private String tenLoaiBH;
    private BigDecimal tyLeChiTra = BigDecimal.ZERO;
    private BigDecimal mucToiDa = BigDecimal.ZERO;

    private BigDecimal tienBHChiTra = BigDecimal.ZERO;
    private BigDecimal tienBNThucThu = BigDecimal.ZERO;

    private boolean thieuDonGia;
    private String lyDoThieuDonGia;

    // Thông tin hóa đơn nếu đã thanh toán (M06b)
    private boolean daThanhToan;
    private String maHoaDon;
    private LocalDateTime ngayThanhToan;
    private String tenThuNgan;

    public String getTienKhamText() {
        return CurrencyFormatUtils.formatVnd(tienKham);
    }

    public String getTienThuocText() {
        return CurrencyFormatUtils.formatVnd(tienThuoc);
    }

    public String getTongChiPhiText() {
        return CurrencyFormatUtils.formatVnd(tongChiPhi);
    }

    public String getTienBHChiTraText() {
        if (tienBHChiTra == null || tienBHChiTra.compareTo(BigDecimal.ZERO) == 0) {
            return "0 VNĐ";
        }
        return "-" + CurrencyFormatUtils.formatVnd(tienBHChiTra);
    }

    public String getTienBNThucThuText() {
        return CurrencyFormatUtils.formatVnd(tienBNThucThu);
    }

    public String getMoTaHinhThucBH() {
        String ten = (tenLoaiBH != null && !tenLoaiBH.isBlank()) ? tenLoaiBH : "Không bảo hiểm";
        if (tyLeChiTra == null || tyLeChiTra.compareTo(BigDecimal.ZERO) <= 0) {
            return ten + " (0%, tự túc 100%)";
        }
        return String.format("%s (%s, tối đa %s)",
                ten,
                CurrencyFormatUtils.formatPercent(tyLeChiTra),
                CurrencyFormatUtils.formatDongShort(mucToiDa));
    }

    public String getCongThucBHLabel() {
        return String.format("BH chi trả (B = min(%s×T, %s, T)):",
                CurrencyFormatUtils.formatPercent(tyLeChiTra),
                CurrencyFormatUtils.formatNumber(mucToiDa));
    }

    public String getNgayThanhToanText() {
        if (ngayThanhToan == null) {
            return "";
        }
        return "Đã thu lúc " + ngayThanhToan.format(PAID_TIME_FMT);
    }

    public BigDecimal getTienKham() { return tienKham; }
    public void setTienKham(BigDecimal tienKham) { this.tienKham = tienKham; }
    public BigDecimal getTienThuoc() { return tienThuoc; }
    public void setTienThuoc(BigDecimal tienThuoc) { this.tienThuoc = tienThuoc; }
    public BigDecimal getTongChiPhi() { return tongChiPhi; }
    public void setTongChiPhi(BigDecimal tongChiPhi) { this.tongChiPhi = tongChiPhi; }
    public String getMaLoaiBH() { return maLoaiBH; }
    public void setMaLoaiBH(String maLoaiBH) { this.maLoaiBH = maLoaiBH; }
    public String getTenLoaiBH() { return tenLoaiBH; }
    public void setTenLoaiBH(String tenLoaiBH) { this.tenLoaiBH = tenLoaiBH; }
    public BigDecimal getTyLeChiTra() { return tyLeChiTra; }
    public void setTyLeChiTra(BigDecimal tyLeChiTra) { this.tyLeChiTra = tyLeChiTra; }
    public BigDecimal getMucToiDa() { return mucToiDa; }
    public void setMucToiDa(BigDecimal mucToiDa) { this.mucToiDa = mucToiDa; }
    public BigDecimal getTienBHChiTra() { return tienBHChiTra; }
    public void setTienBHChiTra(BigDecimal tienBHChiTra) { this.tienBHChiTra = tienBHChiTra; }
    public BigDecimal getTienBNThucThu() { return tienBNThucThu; }
    public void setTienBNThucThu(BigDecimal tienBNThucThu) { this.tienBNThucThu = tienBNThucThu; }
    public boolean isThieuDonGia() { return thieuDonGia; }
    public void setThieuDonGia(boolean thieuDonGia) { this.thieuDonGia = thieuDonGia; }
    public String getLyDoThieuDonGia() { return lyDoThieuDonGia; }
    public void setLyDoThieuDonGia(String lyDoThieuDonGia) { this.lyDoThieuDonGia = lyDoThieuDonGia; }
    public boolean isDaThanhToan() { return daThanhToan; }
    public void setDaThanhToan(boolean daThanhToan) { this.daThanhToan = daThanhToan; }
    public String getMaHoaDon() { return maHoaDon; }
    public void setMaHoaDon(String maHoaDon) { this.maHoaDon = maHoaDon; }
    public LocalDateTime getNgayThanhToan() { return ngayThanhToan; }
    public void setNgayThanhToan(LocalDateTime ngayThanhToan) { this.ngayThanhToan = ngayThanhToan; }
    public String getTenThuNgan() { return tenThuNgan; }
    public void setTenThuNgan(String tenThuNgan) { this.tenThuNgan = tenThuNgan; }
}
