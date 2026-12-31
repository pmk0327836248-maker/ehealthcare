package com.ehealthcare.ehealthcare.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Nationalized;
import java.math.BigDecimal;

@Entity
@Table(name = "ChuyenKhoa")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class ChuyenKhoa {
    @Id
    @Column(name = "MaChuyenKhoa", length = 10)
    private String maChuyenKhoa;

    @Nationalized
    @Column(name = "TenChuyenKhoa", length = 100, nullable = false, unique = true)
    private String tenChuyenKhoa;

    @Column(name = "DonGiaKham", precision = 18, scale = 0, nullable = false)
    private BigDecimal donGiaKham;

    @Nationalized
    @Column(name = "TrangThai", length = 30, nullable = false)
    private String trangThai;
}