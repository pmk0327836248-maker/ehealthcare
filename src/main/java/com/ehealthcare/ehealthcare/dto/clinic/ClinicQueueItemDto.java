package com.ehealthcare.ehealthcare.dto.clinic;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class ClinicQueueItemDto {

    private Integer maLuotDK;
    private Integer soThuTu;
    private String maBenhNhan;
    private String hoTenBenhNhan;
    private String gioiTinh;
    private int tuoi;
    private String maTheTu;
    private String tenLoaiBH;
    private String trangThai;
    private LocalDateTime thoiGianDangKy;
    private boolean daLuuPhieuKham;
    private String maPhieuKham;

    public String getSoThuTuFormatted() {
        return soThuTu != null ? String.format("%02d", soThuTu) : "--";
    }
}
