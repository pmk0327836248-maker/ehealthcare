package com.ehealthcare.ehealthcare.repository;

import com.ehealthcare.ehealthcare.entity.HoaDon;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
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

    @Query("""
            SELECT hd.maHoaDon FROM HoaDon hd
            WHERE hd.maHoaDon LIKE CONCAT(:prefix, '%')
            ORDER BY hd.maHoaDon DESC
            """)
    List<String> findMaHoaDonByPrefixOrderByDesc(@Param("prefix") String prefix, Pageable pageable);

    /**
     * UC17 (M13): Tổng hợp trực tiếp từ các hóa đơn 'Đã thanh toán' (BR18, FR44-45, NFR05).
     * Lọc theo khoảng [tuThoiDiem, denThoiDiemExclusive) và tùy chọn Chuyên khoa / Bác sĩ.
     */
    @Query("""
            SELECT hd FROM HoaDon hd
            JOIN FETCH hd.phieuKham pk
            JOIN FETCH pk.benhNhan bn
            JOIN FETCH pk.chuyenKhoa ck
            JOIN FETCH pk.bacSi bs
            JOIN FETCH hd.loaiBaoHiem lbh
            JOIN FETCH hd.nhanVienThuNgan nv
            WHERE hd.trangThai = :trangThaiDaThanhToan
              AND hd.ngayThanhToan >= :tuThoiDiem
              AND hd.ngayThanhToan < :denThoiDiemExclusive
              AND (:maChuyenKhoa IS NULL OR ck.maChuyenKhoa = :maChuyenKhoa)
              AND (:maBacSi IS NULL OR bs.maBacSi = :maBacSi)
            ORDER BY hd.ngayThanhToan DESC, hd.maHoaDon DESC
            """)
    List<HoaDon> findPaidInvoicesForStatistics(
            @Param("trangThaiDaThanhToan") String trangThaiDaThanhToan,
            @Param("tuThoiDiem") LocalDateTime tuThoiDiem,
            @Param("denThoiDiemExclusive") LocalDateTime denThoiDiemExclusive,
            @Param("maChuyenKhoa") String maChuyenKhoa,
            @Param("maBacSi") String maBacSi);
}
