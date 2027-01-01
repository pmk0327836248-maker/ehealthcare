package com.ehealthcare.ehealthcare.dto.clinic;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@Builder
public class PatientBm2SummaryDto {

    private String maBenhNhan;
    private String hoTen;
    private String gioiTinh;
    private int tuoi;
    private String maTheTu;
    private String nhomMau;
    private String yeuToRh;
    private BigDecimal chieuCao;
    private BigDecimal canNang;
    private Integer nhipTim;
    private LocalDate ngayDo;

    public String getNhomMauDisplay() {
        if (nhomMau == null || nhomMau.isBlank()) {
            return "--";
        }
        return (yeuToRh != null && !yeuToRh.isBlank()) ? nhomMau + " (" + yeuToRh + ")" : nhomMau;
    }
}
