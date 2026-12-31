package com.ehealthcare.ehealthcare.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Nationalized;
import java.time.LocalDate;

@Entity
@Table(name = "TheBaoHiem")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class TheBaoHiem {
    @Id
    @Column(name = "MaTheTu", length = 30)
    private String maTheTu;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "MaBenhNhan", nullable = false, unique = true)
    private BenhNhan benhNhan;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "MaLoaiBH", nullable = false)
    private LoaiBaoHiem loaiBaoHiem;

    @Column(name = "NgayCap", nullable = false)
    private LocalDate ngayCap;

    @Column(name = "NgayHetHan", nullable = false)
    private LocalDate ngayHetHan;

    @Nationalized
    @Column(name = "TrangThai", length = 30, nullable = false)
    private String trangThai;
}