package com.hirestack.repository;

import com.hirestack.entity.Application;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ApplicationRepository extends JpaRepository<Application, Long> {
    Optional<Application> findByIdAndEmployeeId(Long id, Long employeeId);
    List<Application> findByEmployeeIdOrderByAppliedAtDesc(Long employeeId);
    List<Application> findByJobIdOrderByAppliedAtDesc(Long jobId);
    boolean existsByJobIdAndEmployeeId(Long jobId, Long employeeId);
    List<Application> findByCvId(Long cvId);
    long countByEmployeeIdAndStatus(Long employeeId, String status);
    long countByEmployeeId(Long employeeId);
}
