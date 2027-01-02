// 8. BacSiRepository.java
package com.ehealthcare.ehealthcare.repository;

import com.ehealthcare.ehealthcare.entity.BacSi;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface BacSiRepository extends JpaRepository<BacSi, String> {

    @Query("SELECT bs FROM BacSi bs JOIN FETCH bs.chuyenKhoa ORDER BY bs.hoTen ASC")
    List<BacSi> findAllWithChuyenKhoaOrderByHoTen();
}