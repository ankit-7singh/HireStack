package com.hirestack.repository;

import com.hirestack.entity.JobPosting;
import org.springframework.data.jpa.repository.*;
import java.util.*;

public interface JobPostingRepository extends JpaRepository<JobPosting, Long> {
    List<JobPosting> findByStatusOrderByCreatedAtDesc(String status);

    List<JobPosting> findByRecruiterIdOrderByCreatedAtDesc(Long recruiterId);

    Optional<JobPosting> findByIdAndRecruiterId(Long id, Long recruiterId);
}
