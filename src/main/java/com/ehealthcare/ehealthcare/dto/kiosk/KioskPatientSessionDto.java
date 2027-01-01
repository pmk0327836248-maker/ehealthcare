package com.ehealthcare.ehealthcare.dto.kiosk;

import lombok.Builder;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Phiên làm việc của bệnh nhân trên Kiosk sau khi quét thẻ bảo hiểm từ hợp lệ (UC06).
 */
@Data
@Builder
public class KioskPatientSessionDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private String maBenhNhan;
    private String maTheTu;
    private String hoTen;
    private LocalDate ngaySinh;
    private String gioiTinh;
    private int tuoi;
    private String danhXung;
    private String loiChao;

    private String maLoaiBH;
    private String tenLoaiBH;
    private BigDecimal tyLeChiTra;
    private BigDecimal mucToiDa;
    private String moTaQuyenLoi;
    private LocalDate ngayHetHan;
    private String trangThaiThe;
}
