package com.hirestack.repository;

import com.hirestack.entity.Cv;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface CvRepository extends JpaRepository<Cv, Long> {
    Optional<Cv> findTopByEmployeeIdOrderByVersionDesc(Long employeeId);

    List<Cv> findByEmployeeIdOrderByVersionDesc(Long employeeId);

    Optional<Cv> findByIdAndEmployeeId(Long id, Long employeeId);
}
