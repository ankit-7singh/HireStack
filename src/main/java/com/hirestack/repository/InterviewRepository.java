package com.hirestack.repository;

import com.hirestack.entity.Interview;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface InterviewRepository extends JpaRepository<Interview, Long> {
    List<Interview> findAllByOrderByScheduledAtAsc();
    List<Interview> findByApplicationIdOrderByScheduledAtAsc(Long applicationId); void deleteByApplicationId(Long applicationId);
    List<Interview> findByApplicationIdInOrderByScheduledAtAsc(java.util.Collection<Long> applicationIds);
}
