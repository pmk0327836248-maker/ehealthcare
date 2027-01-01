package com.ehealthcare.ehealthcare.dto.pharmacy;

import com.ehealthcare.ehealthcare.common.CurrencyFormatUtils;

import java.math.BigDecimal;

/**
 * Chi tiết 01 dòng thuốc hiển thị trong Khối 2 của màn hình M06a / M06b (UC13, BR09, FR36, FR37).
 */
public class ChiTietThuocViewDto {

    private int stt;
    private Integer maCTDonThuoc;
    private String maThuoc;
    private String tenThuoc;
    private String donViTinh;
    private Integer tongSoLuong;

    private BigDecimal lieuSang;
    private BigDecimal lieuTrua;
    private BigDecimal lieuChieu;
    private BigDecimal lieuToi;
    private String thoiDiemUong;

    private BigDecimal donGiaTaiThoiDiem;
    private BigDecimal thanhTien;
    private boolean thieuDonGia;

    private Integer soLuongTon;
    private boolean duTonKho;
    private String trangThaiTonKho; // BINH_THUONG | SAP_HET | HET_HANG | THIEU_KHO

    public String getMoTaLieuDung() {
        return String.format(
                "Sáng %s — Trưa %s — Chiều %s — Tối %s",
                CurrencyFormatUtils.formatLieu(lieuSang),
                CurrencyFormatUtils.formatLieu(lieuTrua),
                CurrencyFormatUtils.formatLieu(lieuChieu),
                CurrencyFormatUtils.formatLieu(lieuToi)
        );
    }

    public String getThoiDiemUongHienThi() {
        if (thoiDiemUong == null || thoiDiemUong.isBlank()) {
            return "Chưa rõ thời điểm uống";
        }
        return "Uống " + thoiDiemUong.toUpperCase();
    }

    public String getDonGiaText() {
        return thieuDonGia ? "Thiếu đơn giá" : CurrencyFormatUtils.formatDongShort(donGiaTaiThoiDiem);
    }

    public String getThanhTienText() {
        return thieuDonGia ? "—" : CurrencyFormatUtils.formatVnd(thanhTien);
    }

    public String getDonViTinhThuong() {
        return donViTinh == null ? "" : donViTinh.toLowerCase();
    }

    public int getStt() { return stt; }
    public void setStt(int stt) { this.stt = stt; }
    public Integer getMaCTDonThuoc() { return maCTDonThuoc; }
    public void setMaCTDonThuoc(Integer maCTDonThuoc) { this.maCTDonThuoc = maCTDonThuoc; }
    public String getMaThuoc() { return maThuoc; }
    public void setMaThuoc(String maThuoc) { this.maThuoc = maThuoc; }
    public String getTenThuoc() { return tenThuoc; }
    public void setTenThuoc(String tenThuoc) { this.tenThuoc = tenThuoc; }
    public String getDonViTinh() { return donViTinh; }
    public void setDonViTinh(String donViTinh) { this.donViTinh = donViTinh; }
    public Integer getTongSoLuong() { return tongSoLuong; }
    public void setTongSoLuong(Integer tongSoLuong) { this.tongSoLuong = tongSoLuong; }
    public BigDecimal getLieuSang() { return lieuSang; }
    public void setLieuSang(BigDecimal lieuSang) { this.lieuSang = lieuSang; }
    public BigDecimal getLieuTrua() { return lieuTrua; }
    public void setLieuTrua(BigDecimal lieuTrua) { this.lieuTrua = lieuTrua; }
    public BigDecimal getLieuChieu() { return lieuChieu; }
    public void setLieuChieu(BigDecimal lieuChieu) { this.lieuChieu = lieuChieu; }
    public BigDecimal getLieuToi() { return lieuToi; }
    public void setLieuToi(BigDecimal lieuToi) { this.lieuToi = lieuToi; }
    public String getThoiDiemUong() { return thoiDiemUong; }
    public void setThoiDiemUong(String thoiDiemUong) { this.thoiDiemUong = thoiDiemUong; }
    public BigDecimal getDonGiaTaiThoiDiem() { return donGiaTaiThoiDiem; }
    public void setDonGiaTaiThoiDiem(BigDecimal donGiaTaiThoiDiem) { this.donGiaTaiThoiDiem = donGiaTaiThoiDiem; }
    public BigDecimal getThanhTien() { return thanhTien; }
    public void setThanhTien(BigDecimal thanhTien) { this.thanhTien = thanhTien; }
    public boolean isThieuDonGia() { return thieuDonGia; }
    public void setThieuDonGia(boolean thieuDonGia) { this.thieuDonGia = thieuDonGia; }
    public Integer getSoLuongTon() { return soLuongTon; }
    public void setSoLuongTon(Integer soLuongTon) { this.soLuongTon = soLuongTon; }
    public boolean isDuTonKho() { return duTonKho; }
    public void setDuTonKho(boolean duTonKho) { this.duTonKho = duTonKho; }
    public String getTrangThaiTonKho() { return trangThaiTonKho; }
    public void setTrangThaiTonKho(String trangThaiTonKho) { this.trangThaiTonKho = trangThaiTonKho; }
}
