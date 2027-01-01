package com.ehealthcare.ehealthcare.repository;

import com.ehealthcare.ehealthcare.entity.ChiTietDonThuoc;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ChiTietDonThuocRepository extends JpaRepository<ChiTietDonThuoc, Integer> {

    @Query("""
            SELECT ct FROM ChiTietDonThuoc ct
            JOIN FETCH ct.thuoc t
            WHERE ct.phieuKham.maPhieuKham = :maPhieuKham
            ORDER BY ct.maCTDonThuoc ASC
            """)
    List<ChiTietDonThuoc> findByMaPhieuKhamWithThuoc(@Param("maPhieuKham") String maPhieuKham);
}
