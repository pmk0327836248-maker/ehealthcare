package com.ehealthcare.ehealthcare.dto.patient;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;

/**
 * Dòng tóm tắt hồ sơ bệnh nhân hiển thị trên bảng danh sách M09a (UC01) và đầu trang M09b (UC02).
 */
@Data
@Builder
public class PatientSummaryDto {

    private String maBenhNhan;
    private String maTheTu;
    private String hoTen;
    private LocalDate ngaySinh;
    private String gioiTinh;
    private String diaChi;
    private String sdtBenhNhan;
    private String sdtNguoiNha;
    private String maLoaiBH;
    private String tenLoaiBH;
    private LocalDate ngayCap;
    private LocalDate ngayHetHan;
    private String trangThaiThe;
    private String nhomMau;
    private String yeuToRh;

    public boolean isCardExpired() {
        return ngayHetHan != null && ngayHetHan.isBefore(LocalDate.now());
    }
}
