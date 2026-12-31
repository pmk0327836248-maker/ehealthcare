package com.ehealthcare.ehealthcare.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;

@Entity
@Table(name = "LichTruc")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class LichTruc {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "MaLichTruc")
    private Integer maLichTruc;

    @Column(name = "NgayTruc", nullable = false)
    private LocalDate ngayTruc;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "MaCaTruc", nullable = false)
    private CaTruc caTruc;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "MaBacSi", nullable = false)
    private BacSi bacSi;

    @Column(name = "MaPhongKham", length = 15, nullable = false)
    private String maPhongKham;
}