package com.ehealthcare.ehealthcare.dto.kiosk;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Dữ liệu thẻ chọn Chuyên khoa trên màn hình M02 (UC07).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class KioskSpecialtyDto {

    private String maChuyenKhoa;
    private String tenChuyenKhoa;
    private BigDecimal donGiaKham;
    private int soBacSiDangTruc;
}
