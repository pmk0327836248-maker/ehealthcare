package com.ehealthcare.ehealthcare.dto.clinic;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PhieuKhamBm4Dto {

    private String maPhieuKham;
    private Integer maLuotDK;
    private LocalDateTime ngayGioKham;

    private String maBenhNhan;
    private String hoTenBenhNhan;
    private String maTheTu;
    private String gioiTinh;
    private int tuoi;
    private String tenLoaiBH;

    private String maChuyenKhoa;
    private String tenChuyenKhoa;
    private String maBacSi;
    private String trinhDoBacSi;
    private String tenBacSi;
    private String maPhongKham;

    private String trieuChung;
    private String chanDoan;
    private BigDecimal donGiaKhamTaiThoiDiem;
    private boolean coDonThuoc;
    private String trangThaiDon;

    @Builder.Default
    private List<PrescriptionLineDto> chiTietDonThuoc = new ArrayList<>();

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PrescriptionLineDto {
        private int stt;
        private String maThuoc;
        private String tenThuoc;
        private String donViTinh;
        private Integer tongSoLuong;
        private BigDecimal lieuSang;
        private BigDecimal lieuTrua;
        private BigDecimal lieuChieu;
        private BigDecimal lieuToi;
        private String thoiDiemUong;
        private BigDecimal donGiaTaiThoiDiem;
    }

    public String getBacSiDayDu() {
        return (trinhDoBacSi != null && !trinhDoBacSi.isBlank())
                ? trinhDoBacSi + " " + tenBacSi : tenBacSi;
    }
}
