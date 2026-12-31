package com.ehealthcare.ehealthcare.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Nationalized;
import java.time.LocalTime;

@Entity
@Table(name = "CaTruc")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class CaTruc {
    @Id
    @Column(name = "MaCaTruc", length = 10)
    private String maCaTruc;

    @Nationalized
    @Column(name = "TenCaTruc", length = 50, nullable = false)
    private String tenCaTruc;

    @Column(name = "GioBatDau", nullable = false)
    private LocalTime gioBatDau;

    @Column(name = "GioKetThuc", nullable = false)
    private LocalTime gioKetThuc;

    @Column(name = "ThuTu", nullable = false)
    private Integer thuTu;

    @Nationalized
    @Column(name = "TrangThai", length = 30, nullable = false)
    private String trangThai;
}