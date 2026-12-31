package com.hirestack.repository;

import com.hirestack.entity.Application;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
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

    @Query("select a.employeeId as employeeId, count(a) as total from Application a where a.employeeId in :employeeIds and a.status = :status group by a.employeeId")
    List<EmployeeStatusCount> countByEmployeeIdsAndStatus(@Param("employeeIds") Collection<Long> employeeIds,
            @Param("status") String status);

    interface EmployeeStatusCount {
        Long getEmployeeId();
        Long getTotal();
    }
}
