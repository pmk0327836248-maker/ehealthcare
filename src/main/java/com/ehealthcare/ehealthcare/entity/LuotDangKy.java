package com.ehealthcare.ehealthcare.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Nationalized;
import java.time.LocalDateTime;

@Entity
@Table(name = "LuotDangKy")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class LuotDangKy {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "MaLuotDK")
    private Integer maLuotDK;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "MaBenhNhan", nullable = false)
    private BenhNhan benhNhan;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "MaLichTruc", nullable = false)
    private LichTruc lichTruc;

    @Column(name = "SoThuTu", nullable = false)
    private Integer soThuTu;

    @Column(name = "ThoiGianDangKy", nullable = false, columnDefinition = "DATETIME")
    private LocalDateTime thoiGianDangKy;

    @Nationalized
    @Column(name = "TrangThai", length = 30, nullable = false)
    private String trangThai;
}