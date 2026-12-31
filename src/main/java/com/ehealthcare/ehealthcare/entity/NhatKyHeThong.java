package com.ehealthcare.ehealthcare.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Nationalized;
import java.time.LocalDateTime;

@Entity
@Table(name = "NhatKyHeThong")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class NhatKyHeThong {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "MaLog")
    private Integer maLog;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "MaNhanVien", nullable = false)
    private TaiKhoanNhanVien nhanVien;

    @Nationalized
    @Column(name = "HanhDong", length = 100, nullable = false)
    private String hanhDong;

    @Nationalized
    @Column(name = "DoiTuong", length = 50, nullable = false)
    private String doiTuong;

    @Column(name = "MaDoiTuong", length = 30, nullable = false)
    private String maDoiTuong;

    @Column(name = "ThoiDiem", nullable = false, columnDefinition = "DATETIME")
    private LocalDateTime thoiDiem;

    @Nationalized
    @Column(name = "GiaTriCu", columnDefinition = "NVARCHAR(MAX)")
    private String giaTriCu;

    @Nationalized
    @Column(name = "GiaTriMoi", columnDefinition = "NVARCHAR(MAX)")
    private String giaTriMoi;

    @Nationalized
    @Column(name = "GhiChu", length = 255)
    private String ghiChu;
}