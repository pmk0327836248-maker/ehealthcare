package com.ehealthcare.ehealthcare.dto.kiosk;

import lombok.Builder;
import lombok.Data;

/**
 * Thẻ bác sĩ đang trực ca hiện tại trên màn hình M03 (UC08 — cập nhật WebSocket realtime).
 */
@Data
@Builder
public class KioskDoctorQueueDto {

    private String maBacSi;
    private Integer maLichTruc;
    private String hoTen;
    private String trinhDo;
    private String maPhongKham;
    private String tenCaTruc;
    private Integer sttDangKham;
    private long soNguoiCho;

    public String getTenHienThi() {
        return (trinhDo != null && !trinhDo.isBlank()) ? trinhDo + " " + hoTen : hoTen;
    }

    public String getSttDangKhamFormatted() {
        return sttDangKham == null ? "--" : String.format("STT %02d", sttDangKham);
    }
}
