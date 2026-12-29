package com.hirestack.repository;

import com.hirestack.entity.ApplicationStatusHistory;
import org.springframework.data.jpa.repository.*;
import java.util.*;

public interface ApplicationStatusHistoryRepository extends JpaRepository<ApplicationStatusHistory, Long> {
    List<ApplicationStatusHistory> findByApplicationIdOrderByChangedAtAsc(Long id);

    void deleteByApplicationId(Long id);
    List<ApplicationStatusHistory> findByApplicationIdInOrderByApplicationIdAscChangedAtAsc(java.util.Collection<Long> ids);
}
