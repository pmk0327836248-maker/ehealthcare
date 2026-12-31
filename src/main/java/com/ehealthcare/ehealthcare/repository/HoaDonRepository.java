// 15. HoaDonRepository.java
package com.ehealthcare.ehealthcare.repository;
import com.ehealthcare.ehealthcare.entity.HoaDon;
import org.springframework.data.jpa.repository.JpaRepository;
public interface HoaDonRepository extends JpaRepository<HoaDon, String> {}