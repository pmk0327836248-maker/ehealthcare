package com.ehealthcare.ehealthcare.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Nationalized;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "HoSoSucKhoe")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class HoSoSucKhoe {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "MaHoSoSK")
    private Integer maHoSoSK;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "MaBenhNhan", nullable = false)
    private BenhNhan benhNhan;

    @Column(name = "NamCapNhat", nullable = false)
    private Integer namCapNhat;

    @Column(name = "NgayDo", nullable = false)
    private LocalDate ngayDo;

    @Column(name = "ChieuCao", precision = 5, scale = 2, nullable = false)
    private BigDecimal chieuCao;

    @Column(name = "CanNang", precision = 5, scale = 2, nullable = false)
    private BigDecimal canNang;

    @Column(name = "NhipTim", nullable = false)
    private Integer nhipTim;

    @Nationalized
    @Column(name = "GhiChu", length = 255)
    private String ghiChu;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "MaNhanVien", nullable = false)
    private TaiKhoanNhanVien nhanVien;
}
