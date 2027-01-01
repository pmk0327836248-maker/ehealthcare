package com.ehealthcare.ehealthcare.dto.pharmacy;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * View Model đầy đủ cho khung 2 cột M06a / M06b (UC13 - Quầy phát thuốc &amp; Thu ngân).
 */
public class PhieuKhamQuayThuocDto {

    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("HH:mm – dd/MM/yyyy");

    public enum TrangThaiManHinh {
        /** M06a: Chưa thanh toán -> Khóa phát thuốc (BR10). */
        M06A_CHO_THANH_TOAN,
        /** M06b: Đã thanh toán & Chờ phát thuốc -> Mở khóa phát thuốc (UC15 / Flowchart 5a Alt 3a). */
        M06B_CHO_PHAT_THUOC,
        /** Đơn thuốc đang tạm dừng xác nhận do phát hiện bất thường (BR19). */
        TAM_DUNG_BR19,
        /** Đã hoàn tất (Đã thanh toán + Đã phát thuốc hoặc Không có đơn) - cảnh báo UC13-2a. */
        DA_HOAN_TAT
    }

    private String maPhieuKham;
    private LocalDateTime ngayGioKham;
    private String maBenhNhan;
    private String hoTenBenhNhan;
    private String sdtBenhNhan;
    private String maTheTu;
    private String trangThaiTheBH;
    private boolean theHetHan;

    private String maChuyenKhoa;
    private String tenChuyenKhoa;
    private String tenBacSi;
    private String trieuChung;
    private String chanDoan;

    private String trangThaiDon;
    private String lyDoBatThuong;
    private String tenNhanVienPhatThuoc;
    private LocalDateTime thoiGianPhatThuoc;

    private ChiPhiTamTinhDto chiPhi = new ChiPhiTamTinhDto();
    private List<ChiTietThuocViewDto> danhSachThuoc = new ArrayList<>();
    private String bieuThucTongTienThuoc;

    private TrangThaiManHinh trangThaiManHinh;
    private boolean coDonThuoc;
    private boolean daThanhToan;
    private boolean choPhepThanhToan;
    private boolean choPhepPhatThuoc;
    private boolean dangKhoaPhatThuoc;
    private boolean tamDungBatThuong;
    private boolean daHoanTat;
    private boolean thieuTonKhoBatKy;
    private String canhBaoTrangThai;

    public String getBenhNhanVaMaTheText() {
        if (maTheTu != null && !maTheTu.isBlank()) {
            return hoTenBenhNhan + " (" + maTheTu + ")";
        }
        return hoTenBenhNhan;
    }

    public String getMaPhieuVaKhoaText() {
        if (tenChuyenKhoa != null && !tenChuyenKhoa.isBlank()) {
            return maPhieuKham + " (" + tenChuyenKhoa + ")";
        }
        return maPhieuKham;
    }

    public String getNgayGioKhamText() {
        return ngayGioKham == null ? "" : ngayGioKham.format(DT_FMT);
    }

    public String getThoiGianPhatThuocText() {
        return thoiGianPhatThuoc == null ? "" : thoiGianPhatThuoc.format(DT_FMT);
    }

    public String getMaPhieuKham() { return maPhieuKham; }
    public void setMaPhieuKham(String maPhieuKham) { this.maPhieuKham = maPhieuKham; }
    public LocalDateTime getNgayGioKham() { return ngayGioKham; }
    public void setNgayGioKham(LocalDateTime ngayGioKham) { this.ngayGioKham = ngayGioKham; }
    public String getMaBenhNhan() { return maBenhNhan; }
    public void setMaBenhNhan(String maBenhNhan) { this.maBenhNhan = maBenhNhan; }
    public String getHoTenBenhNhan() { return hoTenBenhNhan; }
    public void setHoTenBenhNhan(String hoTenBenhNhan) { this.hoTenBenhNhan = hoTenBenhNhan; }
    public String getSdtBenhNhan() { return sdtBenhNhan; }
    public void setSdtBenhNhan(String sdtBenhNhan) { this.sdtBenhNhan = sdtBenhNhan; }
    public String getMaTheTu() { return maTheTu; }
    public void setMaTheTu(String maTheTu) { this.maTheTu = maTheTu; }
    public String getTrangThaiTheBH() { return trangThaiTheBH; }
    public void setTrangThaiTheBH(String trangThaiTheBH) { this.trangThaiTheBH = trangThaiTheBH; }
    public boolean isTheHetHan() { return theHetHan; }
    public void setTheHetHan(boolean theHetHan) { this.theHetHan = theHetHan; }
    public String getMaChuyenKhoa() { return maChuyenKhoa; }
    public void setMaChuyenKhoa(String maChuyenKhoa) { this.maChuyenKhoa = maChuyenKhoa; }
    public String getTenChuyenKhoa() { return tenChuyenKhoa; }
    public void setTenChuyenKhoa(String tenChuyenKhoa) { this.tenChuyenKhoa = tenChuyenKhoa; }
    public String getTenBacSi() { return tenBacSi; }
    public void setTenBacSi(String tenBacSi) { this.tenBacSi = tenBacSi; }
    public String getTrieuChung() { return trieuChung; }
    public void setTrieuChung(String trieuChung) { this.trieuChung = trieuChung; }
    public String getChanDoan() { return chanDoan; }
    public void setChanDoan(String chanDoan) { this.chanDoan = chanDoan; }
    public String getTrangThaiDon() { return trangThaiDon; }
    public void setTrangThaiDon(String trangThaiDon) { this.trangThaiDon = trangThaiDon; }
    public String getLyDoBatThuong() { return lyDoBatThuong; }
    public void setLyDoBatThuong(String lyDoBatThuong) { this.lyDoBatThuong = lyDoBatThuong; }
    public String getTenNhanVienPhatThuoc() { return tenNhanVienPhatThuoc; }
    public void setTenNhanVienPhatThuoc(String tenNhanVienPhatThuoc) { this.tenNhanVienPhatThuoc = tenNhanVienPhatThuoc; }
    public LocalDateTime getThoiGianPhatThuoc() { return thoiGianPhatThuoc; }
    public void setThoiGianPhatThuoc(LocalDateTime thoiGianPhatThuoc) { this.thoiGianPhatThuoc = thoiGianPhatThuoc; }
    public ChiPhiTamTinhDto getChiPhi() { return chiPhi; }
    public void setChiPhi(ChiPhiTamTinhDto chiPhi) { this.chiPhi = chiPhi; }
    public List<ChiTietThuocViewDto> getDanhSachThuoc() { return danhSachThuoc; }
    public void setDanhSachThuoc(List<ChiTietThuocViewDto> danhSachThuoc) { this.danhSachThuoc = danhSachThuoc; }
    public String getBieuThucTongTienThuoc() { return bieuThucTongTienThuoc; }
    public void setBieuThucTongTienThuoc(String bieuThucTongTienThuoc) { this.bieuThucTongTienThuoc = bieuThucTongTienThuoc; }
    public TrangThaiManHinh getTrangThaiManHinh() { return trangThaiManHinh; }
    public void setTrangThaiManHinh(TrangThaiManHinh trangThaiManHinh) { this.trangThaiManHinh = trangThaiManHinh; }
    public boolean isCoDonThuoc() { return coDonThuoc; }
    public void setCoDonThuoc(boolean coDonThuoc) { this.coDonThuoc = coDonThuoc; }
    public boolean isDaThanhToan() { return daThanhToan; }
    public void setDaThanhToan(boolean daThanhToan) { this.daThanhToan = daThanhToan; }
    public boolean isChoPhepThanhToan() { return choPhepThanhToan; }
    public void setChoPhepThanhToan(boolean choPhepThanhToan) { this.choPhepThanhToan = choPhepThanhToan; }
    public boolean isChoPhepPhatThuoc() { return choPhepPhatThuoc; }
    public void setChoPhepPhatThuoc(boolean choPhepPhatThuoc) { this.choPhepPhatThuoc = choPhepPhatThuoc; }
    public boolean isDangKhoaPhatThuoc() { return dangKhoaPhatThuoc; }
    public void setDangKhoaPhatThuoc(boolean dangKhoaPhatThuoc) { this.dangKhoaPhatThuoc = dangKhoaPhatThuoc; }
    public boolean isTamDungBatThuong() { return tamDungBatThuong; }
    public void setTamDungBatThuong(boolean tamDungBatThuong) { this.tamDungBatThuong = tamDungBatThuong; }
    public boolean isDaHoanTat() { return daHoanTat; }
    public void setDaHoanTat(boolean daHoanTat) { this.daHoanTat = daHoanTat; }
    public boolean isThieuTonKhoBatKy() { return thieuTonKhoBatKy; }
    public void setThieuTonKhoBatKy(boolean thieuTonKhoBatKy) { this.thieuTonKhoBatKy = thieuTonKhoBatKy; }
    public String getCanhBaoTrangThai() { return canhBaoTrangThai; }
    public void setCanhBaoTrangThai(String canhBaoTrangThai) { this.canhBaoTrangThai = canhBaoTrangThai; }
}
