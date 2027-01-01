package com.ehealthcare.ehealthcare.dto.kiosk;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Dữ liệu Biểu mẫu BM3 — Phiếu số thứ tự khám bệnh hiển thị và in tại M04 (UC08).
 */
@Data
@Builder
public class QueueTicketBm3Dto {

    private Integer maLuotDK;
    private Integer soThuTu;
    private LocalDate ngayKham;
    private LocalDateTime gioCap;
    private String hoTenBenhNhan;
    private String maTheTu;
    private String tenChuyenKhoa;
    private String tenCaTruc;
    private String khungGioCa;
    private String trinhDoBacSi;
    private String tenBacSi;
    private String maPhongKham;

    public String getSoThuTuFormatted() {
        return soThuTu != null ? String.format("%02d", soThuTu) : "--";
    }

    public String getBacSiVaPhongDisplay() {
        String bs = (trinhDoBacSi != null && !trinhDoBacSi.isBlank())
                ? trinhDoBacSi + " " + tenBacSi : tenBacSi;
        return bs + " / Phòng " + maPhongKham;
    }
}
