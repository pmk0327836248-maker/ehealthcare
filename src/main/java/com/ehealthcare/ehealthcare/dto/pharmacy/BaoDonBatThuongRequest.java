package com.ehealthcare.ehealthcare.dto.pharmacy;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class BaoDonBatThuongRequest {

    @NotBlank(message = "Thiếu mã phiếu khám.")
    private String maPhieuKham;

    @NotBlank(message = "Bắt buộc nhập lý do khi báo đơn thuốc bất thường (BR19).")
    @Size(max = 500, message = "Lý do bất thường tối đa 500 ký tự.")
    private String lyDoBatThuong;

    public BaoDonBatThuongRequest() {
    }

    public BaoDonBatThuongRequest(String maPhieuKham, String lyDoBatThuong) {
        this.maPhieuKham = maPhieuKham;
        this.lyDoBatThuong = lyDoBatThuong;
    }

    public String getMaPhieuKham() {
        return maPhieuKham;
    }

    public void setMaPhieuKham(String maPhieuKham) {
        this.maPhieuKham = maPhieuKham;
    }

    public String getLyDoBatThuong() {
        return lyDoBatThuong;
    }

    public void setLyDoBatThuong(String lyDoBatThuong) {
        this.lyDoBatThuong = lyDoBatThuong;
    }
}
