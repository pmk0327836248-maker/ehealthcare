package com.ehealthcare.ehealthcare.dto.clinic;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MedicineSearchDto {

    private String maThuoc;
    private String tenThuoc;
    private String donViTinh;
    private BigDecimal donGia;
    private Integer soLuongTon;
}
