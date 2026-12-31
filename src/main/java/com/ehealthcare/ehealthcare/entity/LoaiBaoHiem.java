package com.ehealthcare.ehealthcare.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Nationalized;
import java.math.BigDecimal;

@Entity
@Table(name = "LoaiBaoHiem")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class LoaiBaoHiem {
    @Id
    @Column(name = "MaLoaiBH", length = 10)
    private String maLoaiBH;

    @Nationalized
    @Column(name = "TenLoaiBH", length = 100, nullable = false, unique = true)
    private String tenLoaiBH;

    @Column(name = "PhiHangThang", precision = 18, scale = 0, nullable = false)
    private BigDecimal phiHangThang;

    @Column(name = "TyLeChiTra", precision = 5, scale = 2, nullable = false)
    private BigDecimal tyLeChiTra;

    @Column(name = "MucToiDa", precision = 18, scale = 0, nullable = false)
    private BigDecimal mucToiDa;
}