package com.ehealthcare.ehealthcare.dto.pharmacy;

import jakarta.validation.constraints.NotBlank;

public class PhatThuocRequest {

    @NotBlank(message = "Thiếu mã phiếu khám cần cấp phát thuốc.")
    private String maPhieuKham;

    public PhatThuocRequest() {
    }

    public PhatThuocRequest(String maPhieuKham) {
        this.maPhieuKham = maPhieuKham;
    }

    public String getMaPhieuKham() {
        return maPhieuKham;
    }

    public void setMaPhieuKham(String maPhieuKham) {
        this.maPhieuKham = maPhieuKham;
    }
}
