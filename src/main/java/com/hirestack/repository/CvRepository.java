package com.hirestack.repository;

import com.hirestack.entity.Cv;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.*;

public interface CvRepository extends JpaRepository<Cv, Long> {
    Optional<Cv> findTopByEmployeeIdOrderByVersionDesc(Long employeeId);

    List<Cv> findByEmployeeIdOrderByVersionDesc(Long employeeId);

    Optional<Cv> findByIdAndEmployeeId(Long id, Long employeeId);

    @Query("select c.id as id, c.originalFilename as originalFilename from Cv c where c.id in :ids")
    List<CvFileName> findFileNamesByIdIn(@Param("ids") Collection<Long> ids);

    interface CvFileName {
        Long getId();
        String getOriginalFilename();
    }
}
