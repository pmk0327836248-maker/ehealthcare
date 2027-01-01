package com.ehealthcare.ehealthcare.dto.pharmacy;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Dòng tóm tắt kết quả tra cứu UC13 khi tìm theo Tên/SĐT/Thẻ BH trả về nhiều phiếu khám.
 */
public class PhieuKhamLookupItemDto {

    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private String maPhieuKham;
    private LocalDateTime ngayGioKham;
    private String hoTenBenhNhan;
    private String maTheTu;
    private String sdtBenhNhan;
    private String tenChuyenKhoa;
    private String chanDoan;
    private String trangThaiThanhToan;
    private String trangThaiDon;
    private boolean daThanhToan;

    public String getNgayGioKhamText() {
        return ngayGioKham == null ? "" : ngayGioKham.format(DT_FMT);
    }

    public String getMaPhieuKham() { return maPhieuKham; }
    public void setMaPhieuKham(String maPhieuKham) { this.maPhieuKham = maPhieuKham; }
    public LocalDateTime getNgayGioKham() { return ngayGioKham; }
    public void setNgayGioKham(LocalDateTime ngayGioKham) { this.ngayGioKham = ngayGioKham; }
    public String getHoTenBenhNhan() { return hoTenBenhNhan; }
    public void setHoTenBenhNhan(String hoTenBenhNhan) { this.hoTenBenhNhan = hoTenBenhNhan; }
    public String getMaTheTu() { return maTheTu; }
    public void setMaTheTu(String maTheTu) { this.maTheTu = maTheTu; }
    public String getSdtBenhNhan() { return sdtBenhNhan; }
    public void setSdtBenhNhan(String sdtBenhNhan) { this.sdtBenhNhan = sdtBenhNhan; }
    public String getTenChuyenKhoa() { return tenChuyenKhoa; }
    public void setTenChuyenKhoa(String tenChuyenKhoa) { this.tenChuyenKhoa = tenChuyenKhoa; }
    public String getChanDoan() { return chanDoan; }
    public void setChanDoan(String chanDoan) { this.chanDoan = chanDoan; }
    public String getTrangThaiThanhToan() { return trangThaiThanhToan; }
    public void setTrangThaiThanhToan(String trangThaiThanhToan) { this.trangThaiThanhToan = trangThaiThanhToan; }
    public String getTrangThaiDon() { return trangThaiDon; }
    public void setTrangThaiDon(String trangThaiDon) { this.trangThaiDon = trangThaiDon; }
    public boolean isDaThanhToan() { return daThanhToan; }
    public void setDaThanhToan(boolean daThanhToan) { this.daThanhToan = daThanhToan; }
}
