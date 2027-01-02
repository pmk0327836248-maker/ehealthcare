package com.ehealthcare.ehealthcare.repository;

import com.ehealthcare.ehealthcare.entity.PhieuKham;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PhieuKhamRepository extends JpaRepository<PhieuKham, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT pk FROM PhieuKham pk WHERE pk.maPhieuKham = :maPhieuKham")
    Optional<PhieuKham> findByIdForUpdate(@Param("maPhieuKham") String maPhieuKham);

    /**
     * Nạp đầy đủ thông tin phiếu khám (JOIN FETCH tránh N+1, đáp ứng NFR09 < 1 giây).
     */
    @Query("""
            SELECT pk FROM PhieuKham pk
            JOIN FETCH pk.benhNhan bn
            JOIN FETCH pk.bacSi bs
            JOIN FETCH pk.chuyenKhoa ck
            LEFT JOIN FETCH pk.nhanVienPhatThuoc nv
            WHERE LOWER(pk.maPhieuKham) = LOWER(:maPhieuKham)
            """)
    Optional<PhieuKham> findDetailByMaPhieuKhamIgnoreCase(@Param("maPhieuKham") String maPhieuKham);

    /**
     * UC13: Tra cứu phiếu khám theo đồng thời 4 tiêu chí (FR30 + Alt 1a):
     * 1. Mã phiếu khám (MaPhieuKham)
     * 2. Mã thẻ bảo hiểm từ (TheBaoHiem.MaTheTu)
     * 3. Họ tên bệnh nhân (BenhNhan.HoTen)
     * 4. Số điện thoại bệnh nhân (BenhNhan.SDTBenhNhan)
     */
    @Query("""
            SELECT DISTINCT pk FROM PhieuKham pk
            JOIN FETCH pk.benhNhan bn
            JOIN FETCH pk.bacSi bs
            JOIN FETCH pk.chuyenKhoa ck
            LEFT JOIN FETCH pk.nhanVienPhatThuoc nv
            WHERE LOWER(pk.maPhieuKham) LIKE LOWER(CONCAT('%', :tuKhoa, '%'))
               OR LOWER(bn.hoTen) LIKE LOWER(CONCAT('%', :tuKhoa, '%'))
               OR bn.sdtBenhNhan LIKE CONCAT('%', :tuKhoa, '%')
               OR EXISTS (
                   SELECT 1 FROM TheBaoHiem tbh
                   WHERE tbh.benhNhan = bn
                     AND LOWER(tbh.maTheTu) LIKE LOWER(CONCAT('%', :tuKhoa, '%'))
               )
            ORDER BY pk.ngayGioKham DESC
            """)
    List<PhieuKham> searchForPharmacy(@Param("tuKhoa") String tuKhoa, Pageable pageable);

    /**
     * Lấy danh sách phiếu khám gần nhất đang chờ xử lý tại quầy (hỗ trợ chọn nhanh).
     */
    @Query("""
            SELECT pk FROM PhieuKham pk
            JOIN FETCH pk.benhNhan bn
            JOIN FETCH pk.bacSi bs
            JOIN FETCH pk.chuyenKhoa ck
            LEFT JOIN FETCH pk.nhanVienPhatThuoc nv
            WHERE pk.trangThaiDon IN :trangThaiList
            ORDER BY pk.ngayGioKham DESC
            """)
    List<PhieuKham> findRecentByTrangThaiDonIn(@Param("trangThaiList") List<String> trangThaiList, Pageable pageable);
}
