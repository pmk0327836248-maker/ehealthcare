package com.ehealthcare.ehealthcare.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Nationalized;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "HoaDon")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class HoaDon {
    @Id
    @Column(name = "MaHoaDon", length = 25)
    private String maHoaDon;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "MaPhieuKham", nullable = false, unique = true)
    private PhieuKham phieuKham;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "MaNhanVien", nullable = false)
    private TaiKhoanNhanVien nhanVienThuNgan;

    @Column(name = "NgayThanhToan", columnDefinition = "DATETIME")
    private LocalDateTime ngayThanhToan;

    @Column(name = "TienKham", precision = 18, scale = 0, nullable = false)
    private BigDecimal tienKham;

    @Column(name = "TienThuoc", precision = 18, scale = 0, nullable = false)
    private BigDecimal tienThuoc;

    @Column(name = "TongChiPhi", precision = 18, scale = 0, nullable = false)
    private BigDecimal tongChiPhi;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "MaLoaiBH", nullable = false)
    private LoaiBaoHiem loaiBaoHiem;

    @Column(name = "TyLeChiTraApDung", precision = 5, scale = 2, nullable = false)
    private BigDecimal tyLeChiTraApDung;

    @Column(name = "MucToiDaApDung", precision = 18, scale = 0, nullable = false)
    private BigDecimal mucToiDaApDung;

    @Column(name = "TienBHChiTra", precision = 18, scale = 0, nullable = false)
    private BigDecimal tienBHChiTra;

    @Column(name = "TienBNThucThu", precision = 18, scale = 0, nullable = false)
    private BigDecimal tienBNThucThu;

    @Nationalized
    @Column(name = "TrangThai", length = 30, nullable = false)
    private String trangThai;
}