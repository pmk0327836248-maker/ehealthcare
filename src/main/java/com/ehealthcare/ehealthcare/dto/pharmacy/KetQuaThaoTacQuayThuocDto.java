package com.ehealthcare.ehealthcare.dto.pharmacy;

/**
 * Phản hồi chuẩn JSON cho các thao tác nghiệp vụ tại Quầy thuốc &amp; Thu ngân (UC14, UC15, BR19).
 */
public class KetQuaThaoTacQuayThuocDto {

    private boolean thanhCong;
    private String maLoi;
    private String thongBao;
    private PhieuKhamQuayThuocDto phieu;
    private HoaDonBm5Dto hoaDonBm5;

    public static KetQuaThaoTacQuayThuocDto ok(String thongBao, PhieuKhamQuayThuocDto phieu, HoaDonBm5Dto hoaDonBm5) {
        KetQuaThaoTacQuayThuocDto dto = new KetQuaThaoTacQuayThuocDto();
        dto.setThanhCong(true);
        dto.setThongBao(thongBao);
        dto.setPhieu(phieu);
        dto.setHoaDonBm5(hoaDonBm5);
        return dto;
    }

    public static KetQuaThaoTacQuayThuocDto error(String maLoi, String thongBao) {
        KetQuaThaoTacQuayThuocDto dto = new KetQuaThaoTacQuayThuocDto();
        dto.setThanhCong(false);
        dto.setMaLoi(maLoi);
        dto.setThongBao(thongBao);
        return dto;
    }

    public boolean isThanhCong() {
        return thanhCong;
    }

    public void setThanhCong(boolean thanhCong) {
        this.thanhCong = thanhCong;
    }

    public String getMaLoi() {
        return maLoi;
    }

    public void setMaLoi(String maLoi) {
        this.maLoi = maLoi;
    }

    public String getThongBao() {
        return thongBao;
    }

    public void setThongBao(String thongBao) {
        this.thongBao = thongBao;
    }

    public PhieuKhamQuayThuocDto getPhieu() {
        return phieu;
    }

    public void setPhieu(PhieuKhamQuayThuocDto phieu) {
        this.phieu = phieu;
    }

    public HoaDonBm5Dto getHoaDonBm5() {
        return hoaDonBm5;
    }

    public void setHoaDonBm5(HoaDonBm5Dto hoaDonBm5) {
        this.hoaDonBm5 = hoaDonBm5;
    }
}
