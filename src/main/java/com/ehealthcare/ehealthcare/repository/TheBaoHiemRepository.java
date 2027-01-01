package com.ehealthcare.ehealthcare.repository;

import com.ehealthcare.ehealthcare.entity.TheBaoHiem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface TheBaoHiemRepository extends JpaRepository<TheBaoHiem, String> {

    @Query("""
            SELECT tbh FROM TheBaoHiem tbh
            JOIN FETCH tbh.loaiBaoHiem lbh
            WHERE tbh.benhNhan.maBenhNhan = :maBenhNhan
            ORDER BY CASE WHEN tbh.trangThai = :trangThaiHieuLuc THEN 0 ELSE 1 END,
                     tbh.ngayCap DESC,
                     tbh.ngayHetHan DESC
            """)
    List<TheBaoHiem> findByMaBenhNhanPrioritizingActive(
            @Param("maBenhNhan") String maBenhNhan,
            @Param("trangThaiHieuLuc") String trangThaiHieuLuc);

    @Query("""
            SELECT tbh FROM TheBaoHiem tbh
            JOIN FETCH tbh.loaiBaoHiem lbh
            JOIN FETCH tbh.benhNhan bn
            WHERE bn.maBenhNhan IN :maBenhNhanList
            ORDER BY CASE WHEN tbh.trangThai = :trangThaiHieuLuc THEN 0 ELSE 1 END,
                     tbh.ngayCap DESC
            """)
    List<TheBaoHiem> findByMaBenhNhanInPrioritizingActive(
            @Param("maBenhNhanList") Collection<String> maBenhNhanList,
            @Param("trangThaiHieuLuc") String trangThaiHieuLuc);
}
