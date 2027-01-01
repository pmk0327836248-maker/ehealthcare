package com.ehealthcare.ehealthcare.dto.patient;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Bản ghi lịch sử chỉ số sức khỏe định kỳ qua từng năm (hiển thị tại M09b &amp; M05b).
 */
@Data
@Builder
public class HealthRecordItemDto {

    private Integer maHoSoSK;
    private Integer namCapNhat;
    private LocalDate ngayDo;
    private BigDecimal chieuCao;
    private BigDecimal canNang;
    private Integer nhipTim;
    private String ghiChu;
    private String nguoiCapNhat;
}
