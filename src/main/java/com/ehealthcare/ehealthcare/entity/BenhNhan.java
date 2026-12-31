package com.ehealthcare.ehealthcare.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Nationalized;
import java.time.LocalDate;

@Entity
@Table(name = "BenhNhan")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class BenhNhan {
    @Id
    @Column(name = "MaBenhNhan", length = 15)
    private String maBenhNhan;

    @Nationalized
    @Column(name = "HoTen", length = 100, nullable = false)
    private String hoTen;

    @Column(name = "NgaySinh", nullable = false)
    private LocalDate ngaySinh;

    @Nationalized
    @Column(name = "GioiTinh", length = 10, nullable = false)
    private String gioiTinh;

    @Nationalized
    @Column(name = "DiaChi", length = 255, nullable = false)
    private String diaChi;

    @Column(name = "SDTBenhNhan", length = 15, nullable = false)
    private String sdtBenhNhan;

    @Column(name = "SDTNguoiNha", length = 15, nullable = false)
    private String sdtNguoiNha;

    @Column(name = "NhomMau", length = 5, nullable = false)
    private String nhomMau;

    @Column(name = "YeuToRh", length = 5, nullable = false)
    private String yeuToRh;
}