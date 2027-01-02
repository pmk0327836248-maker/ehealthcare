// 5. ThuocRepository.java
package com.ehealthcare.ehealthcare.repository;

import com.ehealthcare.ehealthcare.entity.Thuoc;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface ThuocRepository extends JpaRepository<Thuoc, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM Thuoc t WHERE t.maThuoc IN :maThuocList ORDER BY t.maThuoc ASC")
    List<Thuoc> findAllByIdInForUpdate(@Param("maThuocList") Collection<String> maThuocList);
}