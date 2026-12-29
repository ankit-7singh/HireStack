package com.hirestack.repository;

import com.hirestack.entity.ApplicationAttempt;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ApplicationAttemptRepository extends JpaRepository<ApplicationAttempt, Long> {
    List<ApplicationAttempt> findByApplicationIdOrderByAttemptNumberDesc(Long applicationId);
    long countByApplicationId(Long applicationId);
    void deleteByApplicationId(Long applicationId);
}
