package com.ehealthcare.ehealthcare.dto.pharmacy;

import com.ehealthcare.ehealthcare.common.CurrencyFormatUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * View Model cho Modal M07 – Xem trước &amp; In Hóa đơn thanh toán viện phí (Biểu mẫu BM5 - UC14).
 * Hỗ trợ đầy đủ 2 nhánh:
 * <ul>
 *     <li>Có đơn thuốc: hiển thị bảng kê thuốc + nút "Đóng &amp; Mở khóa phát thuốc" (khi vừa thanh toán xong).</li>
 *     <li>Không có đơn (Alt 1a): chỉ hiển thị tiền khám chuyên khoa + nút "Đóng".</li>
 * </ul>
 */
public class HoaDonBm5Dto {

    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("HH:mm – dd/MM/yyyy");

    private String maHoaDon;
    private String maPhieuKham;
    private LocalDateTime ngayThanhToan;
    private String trangThai;

    private String maBenhNhan;
    private String hoTenBenhNhan;
    private String sdtBenhNhan;
    private String maTheTu;
    private boolean theHetHan;

    private String tenChuyenKhoa;
    private String tenBacSi;
    private String chanDoan;

    private String maLoaiBH;
    private String tenLoaiBH;
    private BigDecimal tyLeChiTraApDung = BigDecimal.ZERO;
    private BigDecimal mucToiDaApDung = BigDecimal.ZERO;

    private BigDecimal tienKham = BigDecimal.ZERO;
    private BigDecimal tienThuoc = BigDecimal.ZERO;
    private BigDecimal tongChiPhi = BigDecimal.ZERO;
    private BigDecimal tienBHChiTra = BigDecimal.ZERO;
    private BigDecimal tienBNThucThu = BigDecimal.ZERO;

    private String tenNhanVienThuNgan;
    private String trangThaiDon;
    private boolean coDonThuoc;
    private boolean moKhoaPhatThuoc;
    private boolean inLai;

    private List<ChiTietThuocViewDto> danhSachThuoc = new ArrayList<>();

    public String getNgayThanhToanText() {
        return ngayThanhToan == null ? "" : ngayThanhToan.format(DT_FMT);
    }

    public String getMoTaHinhThucBH() {
        String ten = (tenLoaiBH != null && !tenLoaiBH.isBlank()) ? tenLoaiBH : "Không bảo hiểm";
        if (tyLeChiTraApDung == null || tyLeChiTraApDung.compareTo(BigDecimal.ZERO) <= 0) {
            return ten + " (0%, tự túc 100%)";
        }
        return String.format("%s (%s, tối đa %s)",
                ten,
                CurrencyFormatUtils.formatPercent(tyLeChiTraApDung),
                CurrencyFormatUtils.formatDongShort(mucToiDaApDung));
    }

    public String getCongThucBHLabel() {
        return String.format("BH chi trả (B = min(%s×T, %s, T))",
                CurrencyFormatUtils.formatPercent(tyLeChiTraApDung),
                CurrencyFormatUtils.formatNumber(mucToiDaApDung));
    }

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

    public String getNutDongText() {
        return (!inLai && moKhoaPhatThuoc) ? "Đóng & Mở khóa phát thuốc" : "Đóng";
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

    public String getTrangThai() {
        return trangThai;
    }

    public void setTrangThai(String trangThai) {
        this.trangThai = trangThai;
    }

    public String getMaBenhNhan() {
        return maBenhNhan;
    }

    public void setMaBenhNhan(String maBenhNhan) {
        this.maBenhNhan = maBenhNhan;
    }

    public String getHoTenBenhNhan() {
        return hoTenBenhNhan;
    }

    public void setHoTenBenhNhan(String hoTenBenhNhan) {
        this.hoTenBenhNhan = hoTenBenhNhan;
    }

    public String getSdtBenhNhan() {
        return sdtBenhNhan;
    }

    public void setSdtBenhNhan(String sdtBenhNhan) {
        this.sdtBenhNhan = sdtBenhNhan;
    }

    public String getMaTheTu() {
        return maTheTu;
    }

    public void setMaTheTu(String maTheTu) {
        this.maTheTu = maTheTu;
    }

    public boolean isTheHetHan() {
        return theHetHan;
    }

    public void setTheHetHan(boolean theHetHan) {
        this.theHetHan = theHetHan;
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

    public String getChanDoan() {
        return chanDoan;
    }

    public void setChanDoan(String chanDoan) {
        this.chanDoan = chanDoan;
    }

    public String getMaLoaiBH() {
        return maLoaiBH;
    }

    public void setMaLoaiBH(String maLoaiBH) {
        this.maLoaiBH = maLoaiBH;
    }

    public String getTenLoaiBH() {
        return tenLoaiBH;
    }

    public void setTenLoaiBH(String tenLoaiBH) {
        this.tenLoaiBH = tenLoaiBH;
    }

    public BigDecimal getTyLeChiTraApDung() {
        return tyLeChiTraApDung;
    }

    public void setTyLeChiTraApDung(BigDecimal tyLeChiTraApDung) {
        this.tyLeChiTraApDung = tyLeChiTraApDung;
    }

    public BigDecimal getMucToiDaApDung() {
        return mucToiDaApDung;
    }

    public void setMucToiDaApDung(BigDecimal mucToiDaApDung) {
        this.mucToiDaApDung = mucToiDaApDung;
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

    public BigDecimal getTienBNThucThu() {
        return tienBNThucThu;
    }

    public void setTienBNThucThu(BigDecimal tienBNThucThu) {
        this.tienBNThucThu = tienBNThucThu;
    }

    public String getTenNhanVienThuNgan() {
        return tenNhanVienThuNgan;
    }

    public void setTenNhanVienThuNgan(String tenNhanVienThuNgan) {
        this.tenNhanVienThuNgan = tenNhanVienThuNgan;
    }

    public String getTrangThaiDon() {
        return trangThaiDon;
    }

    public void setTrangThaiDon(String trangThaiDon) {
        this.trangThaiDon = trangThaiDon;
    }

    public boolean isCoDonThuoc() {
        return coDonThuoc;
    }

    public void setCoDonThuoc(boolean coDonThuoc) {
        this.coDonThuoc = coDonThuoc;
    }

    public boolean isMoKhoaPhatThuoc() {
        return moKhoaPhatThuoc;
    }

    public void setMoKhoaPhatThuoc(boolean moKhoaPhatThuoc) {
        this.moKhoaPhatThuoc = moKhoaPhatThuoc;
    }

    public boolean isInLai() {
        return inLai;
    }

    public void setInLai(boolean inLai) {
        this.inLai = inLai;
    }

    public List<ChiTietThuocViewDto> getDanhSachThuoc() {
        return danhSachThuoc;
    }

    public void setDanhSachThuoc(List<ChiTietThuocViewDto> danhSachThuoc) {
        this.danhSachThuoc = danhSachThuoc;
    }
}
