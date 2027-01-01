package com.ehealthcare.ehealthcare.repository;

import com.ehealthcare.ehealthcare.entity.HoaDon;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface HoaDonRepository extends JpaRepository<HoaDon, String> {

    @Query("""
            SELECT hd FROM HoaDon hd
            JOIN FETCH hd.loaiBaoHiem lbh
            JOIN FETCH hd.nhanVienThuNgan nv
            WHERE hd.phieuKham.maPhieuKham = :maPhieuKham
            """)
    Optional<HoaDon> findDetailByMaPhieuKham(@Param("maPhieuKham") String maPhieuKham);

    @Query("""
            SELECT hd FROM HoaDon hd
            WHERE hd.phieuKham.maPhieuKham IN :maPhieuKhamList
            """)
    List<HoaDon> findByMaPhieuKhamIn(@Param("maPhieuKhamList") Collection<String> maPhieuKhamList);
}
