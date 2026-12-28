// JobService.java
package com.hirestack.service;

import com.hirestack.dto.JobRequest;
import com.hirestack.entity.JobPosting;
import com.hirestack.repository.JobPostingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.NoSuchElementException;

@Service
public class JobService {
    private final JobPostingRepository jobs;
    private final AuditService audit;

    public JobService(JobPostingRepository jobs, AuditService audit) {
        this.jobs = jobs;
        this.audit = audit;
    }

    public List<JobPosting> openJobs() {
        return jobs.findByStatusOrderByCreatedAtDesc("OPEN");
    }

    public List<JobPosting> allJobs() {
        return jobs.findAll().stream()
                .sorted(java.util.Comparator.comparing(JobPosting::getCreatedAt,
                        java.util.Comparator.nullsLast(java.util.Comparator.reverseOrder())))
                .toList();
    }

    public List<JobPosting> myJobs(Long uid) {
        return jobs.findByRecruiterIdOrderByCreatedAtDesc(uid);
    }

    public JobPosting get(Long id) {
        return jobs.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Job not found"));
    }

    @Transactional
    public JobPosting create(JobPosting job, Long uid) {
        job.setRecruiterId(uid);
        String status = normalizeStatus(job.getStatus(), "OPEN");
        if (!List.of("DRAFT", "OPEN").contains(status)) {
            throw new IllegalArgumentException("Job status must be DRAFT or OPEN");
        }
        validateJob(job);
        job.setStatus(status);
        JobPosting saved = jobs.save(job);
        audit.log(uid, "JOB_CREATED", "JOB", saved.getId(), "Created job: " + saved.getTitle());
        return saved;
    }

    @Transactional
    public JobPosting update(Long id, JobPosting in, Long uid) {
        JobPosting job = jobs.findByIdAndRecruiterId(id, uid)
                .orElseThrow(() -> new NoSuchElementException("Job not found"));
        copy(in, job);
        String status = normalizeStatus(in.getStatus(), job.getStatus());
        if (!List.of("DRAFT", "OPEN", "CLOSED").contains(status)) {
            throw new IllegalArgumentException("Job status must be DRAFT, OPEN or CLOSED");
        }
        validateJob(job);
        job.setStatus(status);
        JobPosting saved = jobs.save(job);
        audit.log(uid, "JOB_UPDATED", "JOB", id, "Updated job: " + saved.getTitle());
        return saved;
    }

    @Transactional
    public JobPosting recruiterUpdate(Long id, JobRequest request, Long recruiterId) {
        JobPosting job = jobs.findByIdAndRecruiterId(id, recruiterId)
                .orElseThrow(() -> new NoSuchElementException("Job not found or not owned by recruiter"));

        JobPosting in = map(request);
        copy(in, job);

        String status = normalizeStatus(request.status(), job.getStatus());
        if (!List.of("DRAFT", "OPEN", "CLOSED").contains(status)) {
            throw new IllegalArgumentException("Job status must be DRAFT, OPEN or CLOSED");
        }
        job.setStatus(status);

        validateJob(job);
        JobPosting saved = jobs.save(job);
        audit.log(recruiterId, "JOB_UPDATED", "JOB", id, "Recruiter updated job: " + saved.getTitle());
        return saved;
    }

    @Transactional
    public JobPosting adminUpdate(
            Long id,
            JobRequest request,
            Long adminId) {

        JobPosting job = get(id);

        JobPosting in = map(request);

        copy(in, job);

        job.setStatus(
                normalizeStatus(
                        request.status(),
                        job.getStatus()
                )
        );

        if (!List.of(
                "DRAFT",
                "OPEN",
                "CLOSED",
                "ARCHIVED"
        ).contains(job.getStatus())) {

            throw new IllegalArgumentException(
                    "Invalid job status"
            );
        }

        validateJob(job);

        JobPosting saved =
                jobs.save(job);

        audit.log(
                adminId,
                "JOB_UPDATED",
                "JOB",
                id,
                "Admin updated job: "
                        + saved.getTitle()
        );

        return saved;
    }

    @Transactional
    public void close(Long id, Long uid) {
        JobPosting job = jobs.findByIdAndRecruiterId(id, uid)
                .orElseThrow(() -> new NoSuchElementException("Job not found"));
        job.setStatus("CLOSED");
        jobs.save(job);
        audit.log(uid, "JOB_CLOSED", "JOB", id, "Closed job: " + job.getTitle());
    }

    @Transactional
    public void adminClose(
            Long id,
            Long adminId) {

        JobPosting job = get(id);

        job.setStatus("CLOSED");

        jobs.save(job);

        audit.log(
                adminId,
                "JOB_CLOSED",
                "JOB",
                id,
                "Admin closed job: "
                        + job.getTitle()
        );
    }

    private void copy(JobPosting in, JobPosting job) {
        job.setTitle(in.getTitle());
        job.setDescription(in.getDescription());
        job.setDepartment(in.getDepartment());
        job.setLocation(in.getLocation());
        job.setEmploymentType(in.getEmploymentType());
        job.setRequiredSkillsJson(in.getRequiredSkillsJson() == null ? "[]" : in.getRequiredSkillsJson());
        job.setPreferredSkillsJson(in.getPreferredSkillsJson() == null ? "[]" : in.getPreferredSkillsJson());
        job.setMinExperienceYears(in.getMinExperienceYears());
        job.setMaxExperienceYears(in.getMaxExperienceYears());
        job.setSalaryMin(in.getSalaryMin());
        job.setSalaryMax(in.getSalaryMax());
        job.setDeadline(in.getDeadline());
    }

    private JobPosting map(JobRequest r) {
        JobPosting j = new JobPosting();
        j.setTitle(r.title());
        j.setDescription(r.description());
        j.setDepartment(r.department());
        j.setLocation(r.location());
        j.setEmploymentType(r.employmentType());
        j.setRequiredSkillsJson(r.requiredSkillsJson());
        j.setPreferredSkillsJson(r.preferredSkillsJson());
        j.setMinExperienceYears(r.minExperienceYears());
        j.setMaxExperienceYears(r.maxExperienceYears());
        j.setSalaryMin(r.salaryMin());
        j.setSalaryMax(r.salaryMax());
        j.setDeadline(r.deadline());
        j.setStatus(r.status());
        return j;
    }

    private String normalizeStatus(String status, String fallback) {
        return status == null || status.isBlank() ? fallback : status.trim().toUpperCase();
    }

    private void validateJob(JobPosting job) {
        if (job.getMinExperienceYears() != null && job.getMaxExperienceYears() != null
                && job.getMinExperienceYears().compareTo(job.getMaxExperienceYears()) > 0) {
            throw new IllegalArgumentException("Minimum experience cannot exceed maximum experience");
        }
        if (job.getSalaryMin() != null && job.getSalaryMax() != null
                && job.getSalaryMin().compareTo(job.getSalaryMax()) > 0) {
            throw new IllegalArgumentException("Minimum salary cannot exceed maximum salary");
        }
    }
}