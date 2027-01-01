package com.ehealthcare.ehealthcare.dto.patient;

import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Form DTO cho M09b (UC02): Thêm bản ghi chỉ số sức khỏe định kỳ năm mới (BM2)
 * và tùy chọn cập nhật đồng thời thông tin liên hệ (Alt 3b).
 */
@Data
public class HealthRecordFormDto {

    private String maBenhNhan;
    private Integer namCapNhat;

    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate ngayDo;

    private BigDecimal chieuCao;
    private BigDecimal canNang;
    private Integer nhipTim;
    private String ghiChu;

    // Tùy chọn cập nhật đồng thời địa chỉ / SĐT (UC02 Alt 3b)
    private boolean capNhatLienHe;
    private String diaChi;
    private String sdtBenhNhan;
    private String sdtNguoiNha;
}
