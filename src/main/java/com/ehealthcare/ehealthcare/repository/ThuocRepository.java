// 5. ThuocRepository.java
package com.ehealthcare.ehealthcare.repository;
import com.ehealthcare.ehealthcare.entity.Thuoc;
import org.springframework.data.jpa.repository.JpaRepository;
public interface ThuocRepository extends JpaRepository<Thuoc, String> {}