// JobController.java
package com.hirestack.controller;

import com.hirestack.dto.JobRequest;
import com.hirestack.entity.JobPosting;
import com.hirestack.security.CurrentUserProvider;
import com.hirestack.service.JobService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/jobs")
public class JobController {
    final JobService service;
    final CurrentUserProvider current;

    public JobController(JobService s, CurrentUserProvider c) {
        service = s;
        current = c;
    }

    @GetMapping
    public List<JobPosting> open() {
        return service.openJobs();
    }

    @GetMapping("/mine")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    public List<JobPosting> mine(Authentication a) {
        return service.myJobs(current.require(a).getId());
    }

    @GetMapping("/{id}")
    public JobPosting get(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping
    @PreAuthorize("hasRole('RECRUITER')")
    public JobPosting create(@Valid @RequestBody JobRequest r, Authentication a) {
        return service.create(map(r), current.require(a).getId());
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    public JobPosting update(@PathVariable Long id, @Valid @RequestBody JobRequest r, Authentication a) {
        Long actorId = current.require(a).getId();
        boolean isAdmin = a != null && a.getAuthorities().stream()
                .anyMatch(auth -> "ROLE_ADMIN".equals(auth.getAuthority()));
        return isAdmin
                ? service.adminUpdate(id, r, actorId)
                : service.recruiterUpdate(id, r, actorId);
    }

    @PostMapping("/{id}/close")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    public void close(@PathVariable Long id, Authentication a) {
        Long actorId = current.require(a).getId();
        boolean isAdmin = a != null && a.getAuthorities().stream()
                .anyMatch(auth -> "ROLE_ADMIN".equals(auth.getAuthority()));
        if (isAdmin) {
            service.adminClose(id, actorId);
        } else {
            service.close(id, actorId);
        }
    }

    private JobPosting map(JobRequest r) {
        JobPosting j = new JobPosting();
        j.setTitle(r.title());
        j.setDescription(r.description());
        j.setDepartment(r.department());
        j.setLocation(r.location());
        j.setEmploymentType(r.employmentType());
        j.setRequiredSkillsJson(r.requiredSkillsJson() == null ? "[]" : r.requiredSkillsJson());
        j.setPreferredSkillsJson(r.preferredSkillsJson() == null ? "[]" : r.preferredSkillsJson());
        j.setMinExperienceYears(r.minExperienceYears());
        j.setMaxExperienceYears(r.maxExperienceYears());
        j.setSalaryMin(r.salaryMin());
        j.setSalaryMax(r.salaryMax());
        j.setDeadline(r.deadline());
        j.setStatus(r.status() == null ? "DRAFT" : r.status());
        return j;
    }
}