package com.ehealthcare.ehealthcare.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Nationalized;
import java.math.BigDecimal;

@Entity
@Table(name = "Thuoc")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Thuoc {
    @Id
    @Column(name = "MaThuoc", length = 15)
    private String maThuoc;

    @Nationalized
    @Column(name = "TenThuoc", length = 150, nullable = false, unique = true)
    private String tenThuoc;

    @Nationalized
    @Column(name = "DonViTinh", length = 30, nullable = false)
    private String donViTinh;

    @Column(name = "DonGia", precision = 18, scale = 0, nullable = false)
    private BigDecimal donGia;

    @Column(name = "SoLuongTon", nullable = false)
    private Integer soLuongTon;

    @Nationalized
    @Column(name = "TrangThai", length = 30, nullable = false)
    private String trangThai;
}