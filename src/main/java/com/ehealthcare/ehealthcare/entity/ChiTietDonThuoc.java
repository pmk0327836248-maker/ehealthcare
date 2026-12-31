package com.ehealthcare.ehealthcare.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Nationalized;
import java.math.BigDecimal;

@Entity
@Table(name = "ChiTietDonThuoc")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class ChiTietDonThuoc {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "MaCTDonThuoc")
    private Integer maCTDonThuoc;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "MaPhieuKham", nullable = false)
    private PhieuKham phieuKham;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "MaThuoc", nullable = false)
    private Thuoc thuoc;

    @Column(name = "TongSoLuong", nullable = false)
    private Integer tongSoLuong;

    @Column(name = "LieuSang", precision = 4, scale = 1, nullable = false)
    private BigDecimal lieuSang;

    @Column(name = "LieuTrua", precision = 4, scale = 1, nullable = false)
    private BigDecimal lieuTrua;

    @Column(name = "LieuChieu", precision = 4, scale = 1, nullable = false)
    private BigDecimal lieuChieu;

    @Column(name = "LieuToi", precision = 4, scale = 1, nullable = false)
    private BigDecimal lieuToi;

    @Nationalized
    @Column(name = "ThoiDiemUong", length = 30, nullable = false)
    private String thoiDiemUong;

    @Column(name = "DonGiaTaiThoiDiem", precision = 18, scale = 0, nullable = false)
    private BigDecimal donGiaTaiThoiDiem;
}