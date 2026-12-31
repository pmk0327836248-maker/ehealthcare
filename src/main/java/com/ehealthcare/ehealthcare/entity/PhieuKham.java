package com.ehealthcare.ehealthcare.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Nationalized;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "PhieuKham")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class PhieuKham {
    @Id
    @Column(name = "MaPhieuKham", length = 25)
    private String maPhieuKham;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "MaLuotDK", nullable = false, unique = true)
    private LuotDangKy luotDangKy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "MaBenhNhan", nullable = false)
    private BenhNhan benhNhan;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "MaBacSi", nullable = false)
    private BacSi bacSi;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "MaChuyenKhoa", nullable = false)
    private ChuyenKhoa chuyenKhoa;

    @Column(name = "NgayGioKham", nullable = false, columnDefinition = "DATETIME")
    private LocalDateTime ngayGioKham;

    @Nationalized
    @Column(name = "TrieuChung", length = 500)
    private String trieuChung;

    @Nationalized
    @Column(name = "ChanDoan", length = 500, nullable = false)
    private String chanDoan;

    @Column(name = "DonGiaKhamTaiThoiDiem", precision = 18, scale = 0, nullable = false)
    private BigDecimal donGiaKhamTaiThoiDiem;

    @Nationalized
    @Column(name = "TrangThaiDon", length = 30, nullable = false)
    private String trangThaiDon;

    @Nationalized
    @Column(name = "LyDoBatThuong", length = 500)
    private String lyDoBatThuong;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "MaNhanVien")
    private TaiKhoanNhanVien nhanVienPhatThuoc;

    @Column(name = "ThoiGianPhatThuoc", columnDefinition = "DATETIME")
    private LocalDateTime thoiGianPhatThuoc;
}