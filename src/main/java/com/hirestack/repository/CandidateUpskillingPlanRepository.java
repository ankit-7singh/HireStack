package com.hirestack.repository;

import com.hirestack.entity.CandidateUpskillingPlan;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface CandidateUpskillingPlanRepository extends JpaRepository<CandidateUpskillingPlan, Long> {
    Optional<CandidateUpskillingPlan> findByApplicationId(Long applicationId);
    Optional<CandidateUpskillingPlan> findTopByEmployeeIdAndCooldownUntilAfterOrderByCooldownUntilDesc(
            Long employeeId, LocalDateTime now);
    List<CandidateUpskillingPlan> findByEmployeeIdOrderByRejectedAtDesc(Long employeeId);
    void deleteByApplicationId(Long applicationId);
    List<CandidateUpskillingPlan> findByApplicationIdIn(java.util.Collection<Long> applicationIds);
}
