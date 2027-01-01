package com.ehealthcare.ehealthcare.dto.clinic;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class PrescriptionItemRequest {

    private String maThuoc;
    private Integer tongSoLuong;
    private BigDecimal lieuSang;
    private BigDecimal lieuTrua;
    private BigDecimal lieuChieu;
    private BigDecimal lieuToi;
    private String thoiDiemUong;
}
