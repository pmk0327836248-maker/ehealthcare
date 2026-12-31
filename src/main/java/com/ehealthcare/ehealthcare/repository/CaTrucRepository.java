// 1. CaTrucRepository.java
package com.ehealthcare.ehealthcare.repository;
import com.ehealthcare.ehealthcare.entity.CaTruc;
import org.springframework.data.jpa.repository.JpaRepository;
public interface CaTrucRepository extends JpaRepository<CaTruc, String> {}