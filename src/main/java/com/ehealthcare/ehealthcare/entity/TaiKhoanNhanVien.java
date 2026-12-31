package com.ehealthcare.ehealthcare.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Nationalized;

@Entity
@Table(name = "TaiKhoanNhanVien")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class TaiKhoanNhanVien {
    @Id
    @Column(name = "MaNhanVien", length = 15)
    private String maNhanVien;

    @Column(name = "TenDangNhap", length = 50, nullable = false, unique = true)
    private String tenDangNhap;

    @Column(name = "MatKhauHash", length = 255, nullable = false)
    private String matKhauHash;

    @Nationalized
    @Column(name = "HoTen", length = 100, nullable = false)
    private String hoTen;

    @Nationalized
    @Column(name = "VaiTro", length = 50, nullable = false)
    private String vaiTro;

    @Nationalized
    @Column(name = "TrangThai", length = 30, nullable = false)
    private String trangThai;
}