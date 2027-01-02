package com.ehealthcare.ehealthcare.dto.pharmacy;

import jakarta.validation.constraints.NotBlank;

public class ThanhToanRequest {

    @NotBlank(message = "Thiếu mã phiếu khám cần thanh toán.")
    private String maPhieuKham;

    public ThanhToanRequest() {
    }

    public ThanhToanRequest(String maPhieuKham) {
        this.maPhieuKham = maPhieuKham;
    }

    public String getMaPhieuKham() {
        return maPhieuKham;
    }

    public void setMaPhieuKham(String maPhieuKham) {
        this.maPhieuKham = maPhieuKham;
    }
}
