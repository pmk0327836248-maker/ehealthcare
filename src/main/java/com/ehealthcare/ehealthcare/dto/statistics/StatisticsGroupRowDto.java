package com.ehealthcare.ehealthcare.dto.statistics;

import com.ehealthcare.ehealthcare.common.CurrencyFormatUtils;

import java.math.BigDecimal;

/**
 * Một dòng tổng hợp thống kê doanh thu &amp; lượt khám theo Chuyên khoa / Bác sĩ / Ngày (UC17 - M13).
 */
public class StatisticsGroupRowDto {

    private String maNhom;
    private String tenNhom;
    private String thongTinPhu; // VD: Tên chuyên khoa của bác sĩ
    private long soLuotKham;
    private BigDecimal tienKham = BigDecimal.ZERO;
    private BigDecimal tienThuoc = BigDecimal.ZERO;
    private BigDecimal tongChiPhi = BigDecimal.ZERO;
    private BigDecimal tienBHChiTra = BigDecimal.ZERO;
    private BigDecimal thucThu = BigDecimal.ZERO;

    public StatisticsGroupRowDto() {
    }

    public StatisticsGroupRowDto(String maNhom, String tenNhom, String thongTinPhu) {
        this.maNhom = maNhom;
        this.tenNhom = tenNhom;
        this.thongTinPhu = thongTinPhu;
    }

    public void addInvoice(BigDecimal kham, BigDecimal thuoc, BigDecimal tong, BigDecimal bh, BigDecimal thuc) {
        this.soLuotKham += 1;
        this.tienKham = this.tienKham.add(safe(kham));
        this.tienThuoc = this.tienThuoc.add(safe(thuoc));
        this.tongChiPhi = this.tongChiPhi.add(safe(tong));
        this.tienBHChiTra = this.tienBHChiTra.add(safe(bh));
        this.thucThu = this.thucThu.add(safe(thuc));
    }

    private BigDecimal safe(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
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
    public String getMaNhom() {
        return maNhom;
    }

    public void setMaNhom(String maNhom) {
        this.maNhom = maNhom;
    }

    public String getTenNhom() {
        return tenNhom;
    }

    public void setTenNhom(String tenNhom) {
        this.tenNhom = tenNhom;
    }

    public String getThongTinPhu() {
        return thongTinPhu;
    }

    public void setThongTinPhu(String thongTinPhu) {
        this.thongTinPhu = thongTinPhu;
    }

    public long getSoLuotKham() {
        return soLuotKham;
    }

    public void setSoLuotKham(long soLuotKham) {
        this.soLuotKham = soLuotKham;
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
}
