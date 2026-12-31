package com.ehealthcare.ehealthcare.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Nationalized;

@Entity
@Table(name = "BacSi")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class BacSi {
    @Id
    @Column(name = "MaBacSi", length = 15)
    private String maBacSi;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "MaNhanVien")
    private TaiKhoanNhanVien taiKhoan;

    @Nationalized
    @Column(name = "HoTen", length = 100, nullable = false)
    private String hoTen;

    @Nationalized
    @Column(name = "TrinhDo", length = 50, nullable = false)
    private String trinhDo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "MaChuyenKhoa", nullable = false)
    private ChuyenKhoa chuyenKhoa;

    @Column(name = "PhongMacDinh", length = 15, nullable = false)
    private String phongMacDinh;

    @Column(name = "SoDienThoai", length = 15, nullable = false)
    private String soDienThoai;

    @Column(name = "EmailNoiBo", length = 100)
    private String emailNoiBo;

    @Nationalized
    @Column(name = "GhiChuChuyenMon", length = 255)
    private String ghiChuChuyenMon;

    @Nationalized
    @Column(name = "TrangThai", length = 30, nullable = false)
    private String trangThai;
}
