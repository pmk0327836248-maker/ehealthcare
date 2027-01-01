package com.ehealthcare.ehealthcare.repository;

import com.ehealthcare.ehealthcare.entity.NhatKyHeThong;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NhatKyHeThongRepository extends JpaRepository<NhatKyHeThong, Integer> {

    List<NhatKyHeThong> findByDoiTuongAndMaDoiTuongOrderByThoiDiemDesc(String doiTuong, String maDoiTuong);

    List<NhatKyHeThong> findByNhanVien_MaNhanVienOrderByThoiDiemDesc(String maNhanVien, Pageable pageable);

    List<NhatKyHeThong> findAllByOrderByThoiDiemDesc(Pageable pageable);
}
