package com.ehealthcare.ehealthcare.dto.pharmacy;

import java.util.ArrayList;
import java.util.List;

/**
 * Kết quả trả về của thao tác Tra cứu phiếu khám UC13.
 */
public class KetQuaTraCuuDto {

    private String tuKhoa;
    private boolean daTimKiem;
    private boolean timThay;
    private String thongBaoLoi;

    private List<PhieuKhamLookupItemDto> danhSachKetQua = new ArrayList<>();
    private PhieuKhamQuayThuocDto phieuKhamDangChon;

    public String getTuKhoa() { return tuKhoa; }
    public void setTuKhoa(String tuKhoa) { this.tuKhoa = tuKhoa; }
    public boolean isDaTimKiem() { return daTimKiem; }
    public void setDaTimKiem(boolean daTimKiem) { this.daTimKiem = daTimKiem; }
    public boolean isTimThay() { return timThay; }
    public void setTimThay(boolean timThay) { this.timThay = timThay; }
    public String getThongBaoLoi() { return thongBaoLoi; }
    public void setThongBaoLoi(String thongBaoLoi) { this.thongBaoLoi = thongBaoLoi; }
    public List<PhieuKhamLookupItemDto> getDanhSachKetQua() { return danhSachKetQua; }
    public void setDanhSachKetQua(List<PhieuKhamLookupItemDto> danhSachKetQua) { this.danhSachKetQua = danhSachKetQua; }
    public PhieuKhamQuayThuocDto getPhieuKhamDangChon() { return phieuKhamDangChon; }
    public void setPhieuKhamDangChon(PhieuKhamQuayThuocDto phieuKhamDangChon) { this.phieuKhamDangChon = phieuKhamDangChon; }
}
