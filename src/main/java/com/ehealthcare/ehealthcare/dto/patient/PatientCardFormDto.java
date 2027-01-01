package com.ehealthcare.ehealthcare.dto.patient;

import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Form DTO cho M09a (UC01): Cấp thẻ bảo hiểm mới / Cập nhật hồ sơ BN & Chuyển đổi gói BH.
 */
@Data
public class PatientCardFormDto {

    private String maBenhNhan;
    private String maTheTu;
    private String hoTen;

    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate ngaySinh;

    private String gioiTinh;
    private String diaChi;
    private String sdtBenhNhan;
    private String sdtNguoiNha;

    // Thông tin thẻ bảo hiểm (BM1)
    private String maLoaiBH;

    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate ngayCap;

    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate ngayHetHan;

    private String trangThaiThe;

    // Chỉ số sức khỏe ban đầu (BM2 — khóa cứng Nhóm máu/Rh khi sửa theo BR16)
    private String nhomMau;
    private String yeuToRh;
    private BigDecimal canNang;
    private BigDecimal chieuCao;
    private Integer nhipTim;
}
