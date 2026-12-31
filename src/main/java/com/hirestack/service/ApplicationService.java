//ApplicationService.java
package com.hirestack.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hirestack.dto.ApplicationView;
import com.hirestack.dto.ApplicationEligibilityView;
import com.hirestack.dto.ApplicationHistoryView;
import com.hirestack.dto.CvDownload;
import com.hirestack.dto.ApplicationAttemptView;
import com.hirestack.dto.ApplicationStatusHistoryView;
import com.hirestack.dto.InterviewView;
import com.hirestack.entity.*;
import com.hirestack.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class ApplicationService {

    private final ApplicationRepository apps;
    private final ApplicationAttemptRepository attempts;
    private final JobPostingRepository jobs;
    private final CvRepository cvs;
    private final UserRepository users;
    private final ApplicationStatusHistoryRepository history;
    private final AtsService ats;
    private final AuditService audit;
    private final EmailService email;
    private final InterviewRepository interviews;
    private final CandidateUpskillingPlanRepository upskillingPlans;
    private final SystemSettingRepository settings;
    private final AiUpskillingService aiUpskilling;
    private final ObjectMapper mapper = new ObjectMapper();

    public ApplicationService(
            ApplicationRepository apps,
            ApplicationAttemptRepository attempts,
            JobPostingRepository jobs,
            CvRepository cvs,
            UserRepository users,
            ApplicationStatusHistoryRepository history,
            AtsService ats,
            AuditService audit,
            EmailService email,
            InterviewRepository interviews,
            CandidateUpskillingPlanRepository upskillingPlans,
            SystemSettingRepository settings,
            AiUpskillingService aiUpskilling) {
        this.apps = apps;
        this.attempts = attempts;
        this.jobs = jobs;
        this.cvs = cvs;
        this.users = users;
        this.history = history;
        this.ats = ats;
        this.audit = audit;
        this.email = email;
        this.interviews = interviews;
        this.upskillingPlans = upskillingPlans;
        this.settings = settings;
        this.aiUpskilling = aiUpskilling;
    }

    public List<ApplicationView> mine(Long employeeId) {
        return apps.findByEmployeeIdOrderByAppliedAtDesc(employeeId)
                .stream().map(this::view).toList();
    }

    public long countMine(Long employeeId) {
        return apps.countByEmployeeId(employeeId);
    }

    public List<ApplicationEligibilityView> mineEligibility(Long employeeId) {
        LocalDateTime now = LocalDateTime.now();
        List<Application> mine = apps.findByEmployeeIdOrderByAppliedAtDesc(employeeId);
        if (mine.isEmpty()) return List.of();
        Map<Long, CandidateUpskillingPlan> plans = upskillingPlans
                .findByApplicationIdIn(mine.stream().map(Application::getId).toList()).stream()
                .collect(java.util.stream.Collectors.toMap(CandidateUpskillingPlan::getApplicationId,
                        plan -> plan, (first, ignored) -> first));
        return mine.stream().map(app -> {
            CandidateUpskillingPlan plan = plans.get(app.getId());
            LocalDateTime until = plan == null ? null : plan.getCooldownUntil();
            boolean cleared = app.isCooldownClearedByAdmin();
            boolean locked = "REJECTED".equals(app.getStatus()) && !cleared
                    && until != null && until.isAfter(now);
            boolean canReapply = "REJECTED".equals(app.getStatus()) && !locked;
            boolean canApply = canReapply || "WITHDRAWN".equals(app.getStatus());
            return new ApplicationEligibilityView(app.getJobId(), app.getStatus(), until,
                    until == null ? null : until.atOffset(java.time.ZoneOffset.ofHoursMinutes(5, 30)).toString(),
                    locked, cleared, canReapply, canApply);
        }).toList();
    }

    public List<ApplicationHistoryView> mineHistory(Long employeeId) {
        List<Application> mine = apps.findByEmployeeIdOrderByAppliedAtDesc(employeeId);
        if (mine.isEmpty()) return List.of();
        List<Long> applicationIds = mine.stream().map(Application::getId).toList();
        Map<Long, String> jobTitles = jobs.findAllById(mine.stream().map(Application::getJobId).distinct().toList())
                .stream().collect(java.util.stream.Collectors.toMap(JobPosting::getId, JobPosting::getTitle));
        Map<Long, List<ApplicationAttemptView>> priorAttempts = attempts
                .findByApplicationIdInOrderByApplicationIdAscAttemptNumberDesc(applicationIds).stream()
                .collect(java.util.stream.Collectors.groupingBy(ApplicationAttempt::getApplicationId,
                        java.util.LinkedHashMap::new,
                        java.util.stream.Collectors.mapping(attempt -> new ApplicationAttemptView(
                                attempt.getAttemptNumber(), attempt.getStatus(), attempt.getAtsScore(),
                                attempt.getAtsMatchedSkills(), attempt.getAtsMissingSkills(), attempt.getCvFilename(),
                                attempt.getAppliedAt(), attempt.getUpdatedAt(), attempt.getRecruiterRemarks(),
                                attempt.getCooldownUntil()), java.util.stream.Collectors.toList())));
        Map<Long, List<ApplicationStatusHistoryView>> statusEvents = history
                .findByApplicationIdInOrderByApplicationIdAscChangedAtAsc(applicationIds).stream()
                .collect(java.util.stream.Collectors.groupingBy(ApplicationStatusHistory::getApplicationId,
                        java.util.LinkedHashMap::new,
                        java.util.stream.Collectors.mapping(event -> new ApplicationStatusHistoryView(
                                event.getFromStatus(), event.getToStatus(), null, event.getChangedAt()),
                                java.util.stream.Collectors.toList())));
        return mine.stream().map(app -> {
            return new ApplicationHistoryView(app.getId(), app.getJobId(),
                    jobTitles.getOrDefault(app.getJobId(), "Unknown job"), app.getStatus(),
                    app.getAtsScore(), app.getAppliedAt(),
                    priorAttempts.getOrDefault(app.getId(), List.of()),
                    statusEvents.getOrDefault(app.getId(), List.of()));
        }).toList();
    }

    public List<ApplicationView> forJob(Long jobId, Long recruiterId) {
        JobPosting job = jobs.findByIdAndRecruiterId(jobId, recruiterId)
                .orElseThrow(() -> new NoSuchElementException("Job not found"));
        return views(apps.findByJobIdOrderByAppliedAtDesc(job.getId()));
    }

    public List<ApplicationView> all() {
        List<Application> records = apps.findAll().stream()
                .sorted(Comparator.comparing(Application::getAppliedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
        return views(records);
    }

    public ApplicationView getForRecruiter(Long id, Long recruiterId) {
        Application a = application(id);
        jobs.findByIdAndRecruiterId(a.getJobId(), recruiterId)
                .orElseThrow(() -> new NoSuchElementException("Application not found"));
        return view(a);
    }

    public ApplicationView getForAdmin(Long id) {
        return view(application(id));
    }

    public Application getEntity(Long id) {
        return application(id);
    }

    @Transactional
    public Application apply(Long employeeId, Long jobId, Long cvId,
            String coverLetter, LocalDate availableFrom) {
        JobPosting job = jobs.findById(jobId)
                .orElseThrow(() -> new NoSuchElementException("Job not found"));

        if (!"OPEN".equals(job.getStatus())) {
            throw new IllegalArgumentException("Job is not open");
        }
        if (job.getDeadline() != null && job.getDeadline().isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Application deadline has passed");
        }

        Application existing = apps.findByEmployeeIdOrderByAppliedAtDesc(employeeId).stream()
                .filter(candidate -> candidate.getJobId().equals(jobId)).findFirst().orElse(null);
        if (existing != null && !Set.of("REJECTED", "WITHDRAWN").contains(existing.getStatus())) {
            throw new IllegalArgumentException("You already applied for this job");
        }

        LocalDateTime now = LocalDateTime.now();
        CandidateUpskillingPlan priorPlan = existing == null ? null
                : upskillingPlans.findByApplicationId(existing.getId()).orElse(null);
        LocalDateTime cooldownUntil = priorPlan == null ? null : priorPlan.getCooldownUntil();
        if (existing != null && "REJECTED".equals(existing.getStatus())
                && !existing.isCooldownClearedByAdmin() && cooldownUntil != null && now.isBefore(cooldownUntil)) {
            throw new IllegalArgumentException(
                    "Re-apply is available on " + cooldownUntil + ".");
        }

        Cv cv = cvs.findByIdAndEmployeeId(cvId, employeeId)
                .orElseThrow(() -> new NoSuchElementException("CV not found"));

        Application a = existing == null ? new Application() : existing;
        String priorStatus = existing == null ? null : existing.getStatus();
        if (existing != null) {
            archiveAttempt(existing);
            interviews.deleteByApplicationId(existing.getId());
            a.setAppliedAt(now);
            a.setRecruiterRemarks(null);
            a.setCooldownClearedByAdmin(false);
        }
        a.setJobId(jobId);
        a.setEmployeeId(employeeId);
        a.setCvId(cvId);
        a.setCvFilenameSnapshot(cv.getOriginalFilename());
        a.setCoverLetter(coverLetter);
        a.setAvailableFrom(availableFrom);
        a.setStatus("APPLIED");

        AtsService.Result result = ats.score(cv, job);
        a.setAtsScore(result.score());
        try {
            a.setAtsMatchedSkills(mapper.writeValueAsString(result.matched()));
            a.setAtsMissingSkills(mapper.writeValueAsString(result.missing()));
        } catch (Exception ignored) {
            a.setAtsMatchedSkills("[]");
            a.setAtsMissingSkills("[]");
        }

        Application saved = apps.save(a);
        if (existing != null) {
            addHistory(saved, priorStatus, "ATS_SCREENING", employeeId,
                    "Candidate re-applied after eligibility was restored");
        }
        saved.setStatus("ATS_SCREENING");
        saved = apps.save(saved);
        if (existing == null) addHistory(saved, null, "ATS_SCREENING", employeeId,
                "Application submitted and ATS screening completed");

        if (result.qualifies()) {
            change(saved, "UNDER_REVIEW", employeeId,
                    "ATS score met the configured screening threshold", true);
        } else {
            change(saved, "REJECTED", employeeId,
                    "ATS score below the configured screening threshold", true);
        }

        audit.log(employeeId, "APPLICATION_SUBMITTED", "APPLICATION", saved.getId(),
                "Candidate submitted an application for job " + job.getTitle());
        return saved;
    }

    @Transactional
    public Application recruiterChange(Long id, Long recruiterId, String to, String note) {
        Application a = application(id);
        jobs.findByIdAndRecruiterId(a.getJobId(), recruiterId)
                .orElseThrow(() -> new NoSuchElementException("Application not found"));
        return change(a, to, recruiterId, note, true);
    }

    @Transactional
    public Application adminChange(Long id, Long adminId, String to, String note) {
        return change(application(id), to, adminId, note, true);
    }

    @Transactional
    public ApplicationView clearCooldown(Long applicationId, Long adminId) {
        Application app = application(applicationId);
        app.setCooldownClearedByAdmin(true);
        apps.save(app);
        upskillingPlans.findByApplicationId(app.getId()).ifPresent(plan -> {
            plan.setCooldownUntil(null);
            upskillingPlans.save(plan);
        });
        audit.log(adminId, "COOLDOWN_CLEARED", "APPLICATION", applicationId,
                "Administrator manually lifted cooldown for candidate #" + app.getEmployeeId());
        return view(app);
    }

    @Transactional
    public void deleteForRecruiter(Long id, Long recruiterId) {
        Application a = application(id);
        jobs.findByIdAndRecruiterId(a.getJobId(), recruiterId)
                .orElseThrow(() -> new NoSuchElementException("Application not found"));
        deleteApplication(a, recruiterId, "Application deleted by recruiter");
    }

    @Transactional
    public void deleteForAdmin(Long id, Long adminId) {
        Application a = application(id);
        deleteApplication(a, adminId, "Application deleted by administrator");
    }

    private void deleteApplication(Application a, Long actor, String reason) {
        Long id = a.getId();
        upskillingPlans.deleteByApplicationId(id);
        history.deleteByApplicationId(id);
        interviews.deleteByApplicationId(id);
        apps.delete(a);
        audit.log(actor, "APPLICATION_DELETED", "APPLICATION", id, reason);
    }

    @Transactional
    public Interview schedule(
            Long id,
            Long recruiterId,
            LocalDateTime scheduledAt,
            String mode,
            String interviewerName,
            String meetingLink,
            String location,
            String notes) {

        Application a = application(id);

        JobPosting job = jobs.findByIdAndRecruiterId(a.getJobId(), recruiterId)
                .orElseThrow(() -> new NoSuchElementException("Application not found"));

        if (!Set.of("SHORTLISTED", "INTERVIEW").contains(a.getStatus())) {
            throw new IllegalArgumentException(
                    "Candidate must be shortlisted before an interview can be scheduled");
        }

        if (scheduledAt == null || !scheduledAt.isAfter(LocalDateTime.now())) {
            throw new IllegalArgumentException("Interview time must be in the future");
        }

        if (!"INTERVIEW".equals(a.getStatus())) {
            change(a, "INTERVIEW", recruiterId, "Interview scheduled", false);
        }

        Interview interview = new Interview();
        interview.setApplicationId(id);
        interview.setScheduledAt(scheduledAt);
        interview.setMode(mode);
        interview.setInterviewerName(interviewerName);
        interview.setLocationOrLink(meetingLink);
        interview.setLocation(location);
        interview.setNotes(notes);
        interview.setCreatedBy(recruiterId);

        Interview saved = interviews.save(interview);

        try {
            email.notifyInterviewScheduled(a, job.getTitle(), saved);
        } catch (Exception e) {
            System.err.println("Interview scheduled, but email notification failed: " + e.getMessage());
        }

        audit.log(recruiterId, "INTERVIEW_SCHEDULED", "APPLICATION", id,
                "Interview scheduled for " + scheduledAt);

        return saved;
    }

    public CvDownload cvForRecruiter(Long applicationId, Long recruiterId, CvStorageService storage)
            throws java.io.IOException {
        Application a = application(applicationId);
        jobs.findByIdAndRecruiterId(a.getJobId(), recruiterId)
                .orElseThrow(() -> new NoSuchElementException("Application not found"));
        return storage.readForApplication(a.getEmployeeId(), a.getCvId());
    }

    public CvDownload cvForAdmin(Long applicationId, CvStorageService storage) throws java.io.IOException {
        Application app = application(applicationId);
        return storage.readForApplication(app.getEmployeeId(), app.getCvId());
    }

    private Application application(Long id) {
        return apps.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Application not found"));
    }

    @Transactional
    public Application change(Application a, String to, Long actor, String note, boolean sendEmail) {
        if (!allowed(a.getStatus(), to)) {
            throw new IllegalArgumentException(
                    "Invalid status transition from " + a.getStatus() + " to " + to);
        }
        String from = a.getStatus();
        a.setStatus(to);
        if (note != null && !note.isBlank()) {
            a.setRecruiterRemarks(note.trim());
        }
        Application saved = apps.save(a);
        addHistory(saved, from, to, actor, note);

        if ("REJECTED".equals(to)) {
            a.setCooldownClearedByAdmin(false);
            apps.save(a);
            CandidateUpskillingPlan plan = createOrUpdateUpskillingPlan(saved);
            if (sendEmail) {
                email.notifyAiRejection(saved, plan, settingDouble("ats.pass_threshold", 60.0));
            }
        } else if (sendEmail) {
            email.notifyApplication(saved, to);
        }

        audit.log(actor, "APPLICATION_STATUS_CHANGED", "APPLICATION", saved.getId(),
                from + " -> " + to + (note == null ? "" : " : " + note));
        return saved;
    }

    private CandidateUpskillingPlan createOrUpdateUpskillingPlan(Application app) {
        int threshold = settingInt("cooldown.rejection_threshold", 3);
        int shortDays = settingInt("cooldown.short_days", 30);
        int longDays = settingInt("cooldown.long_days", 90);
        double passThreshold = settingDouble("ats.pass_threshold", 60.0);

        JobPosting job = jobs.findById(app.getJobId()).orElse(null);
        double score = app.getAtsScore() != null ? app.getAtsScore().doubleValue() : 0.0;
        List<String> missingSkills = parseList(app.getAtsMissingSkills());

        LocalDateTime now = LocalDateTime.now();
        CandidateUpskillingPlan plan = upskillingPlans.findByApplicationId(app.getId())
                .orElseGet(CandidateUpskillingPlan::new);
        int rejectionCount = plan.getId() == null ? 1
                : (plan.getRejectionCount() == null ? 1 : plan.getRejectionCount() + 1);
        int cooldownDays = rejectionCount >= threshold ? longDays : shortDays;
        AiUpskillingService.GeneratedPlan generated = aiUpskilling.generatePlan(
                job, score, passThreshold, missingSkills, rejectionCount, cooldownDays);

        plan.setApplicationId(app.getId());
        plan.setEmployeeId(app.getEmployeeId());
        plan.setRejectionCount(rejectionCount);
        plan.setRejectedAt(now);
        plan.setCooldownUntil(now.plusDays(cooldownDays));
        plan.setAiFeedback(generated.feedback());
        plan.setRoadmapText(generated.roadmapText());
        try {
            plan.setYoutubeLinksJson(mapper.writeValueAsString(generated.youtubeLinks()));
            plan.setCertificationsJson(mapper.writeValueAsString(generated.certifications()));
        } catch (Exception ignored) {
            plan.setYoutubeLinksJson("[]");
            plan.setCertificationsJson("[]");
        }

        return upskillingPlans.save(plan);
    }

    private int settingInt(String key, int fallback) {
        return settings.findById(key)
                .map(SystemSetting::getSettingValue)
                .map(v -> {
                    try { return Integer.parseInt(v.trim()); } catch (Exception e) { return fallback; }
                })
                .orElse(fallback);
    }

    private double settingDouble(String key, double fallback) {
        return settings.findById(key)
                .map(SystemSetting::getSettingValue)
                .map(v -> {
                    try { return Double.parseDouble(v.trim()); } catch (Exception e) { return fallback; }
                })
                .orElse(fallback);
    }

    private List<String> parseList(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return mapper.readValue(json, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            return List.of();
        }
    }

    private boolean allowed(String from, String to) {
        Set<String> editable = Set.of("ATS_SCREENING", "UNDER_REVIEW", "SHORTLISTED", "INTERVIEW", "SELECTED",
                "REJECTED");
        if (to == null || !editable.contains(to) && !"WITHDRAWN".equals(to))
            return false;
        if (Objects.equals(from, to))
            return false;
        if ("WITHDRAWN".equals(to)) {
            return !Set.of("SELECTED", "REJECTED", "WITHDRAWN").contains(from);
        }
        return editable.contains(from) || "APPLIED".equals(from);
    }

    private void addHistory(Application a, String from, String to, Long by, String note) {
        ApplicationStatusHistory h = new ApplicationStatusHistory();
        h.setApplicationId(a.getId());
        h.setFromStatus(from);
        h.setToStatus(to);
        h.setChangedBy(by);
        h.setNote(note);
        history.save(h);
    }

    private ApplicationView view(Application a) {
        JobPosting job = jobs.findById(a.getJobId()).orElse(null);
        User employee = users.findById(a.getEmployeeId()).orElse(null);
        String cvFilename = a.getCvId() == null ? null
                : cvs.findFileNamesByIdIn(List.of(a.getCvId())).stream()
                        .findFirst().map(CvRepository.CvFileName::getOriginalFilename).orElse(null);

        List<Interview> scheduled = interviews.findByApplicationIdOrderByScheduledAtAsc(a.getId());
        CandidateUpskillingPlan plan = upskillingPlans.findByApplicationId(a.getId()).orElse(null);
        int totalRejections = plan != null && plan.getRejectionCount() != null
                ? plan.getRejectionCount()
                : (int) apps.countByEmployeeIdAndStatus(a.getEmployeeId(), "REJECTED");
        return view(a, job, employee, cvFilename, scheduled, plan, totalRejections, LocalDateTime.now());
    }

    private List<ApplicationView> views(List<Application> records) {
        if (records.isEmpty()) return List.of();

        Set<Long> jobIds = new HashSet<>();
        Set<Long> employeeIds = new HashSet<>();
        Set<Long> cvIds = new HashSet<>();
        Set<Long> applicationIds = new HashSet<>();
        for (Application application : records) {
            jobIds.add(application.getJobId());
            employeeIds.add(application.getEmployeeId());
            applicationIds.add(application.getId());
            if (application.getCvId() != null) cvIds.add(application.getCvId());
        }

        Map<Long, JobPosting> jobById = new HashMap<>();
        jobs.findAllById(jobIds).forEach(job -> jobById.put(job.getId(), job));
        Map<Long, User> employeeById = new HashMap<>();
        users.findAllById(employeeIds).forEach(employee -> employeeById.put(employee.getId(), employee));
        Map<Long, String> cvNameById = new HashMap<>();
        if (!cvIds.isEmpty()) {
            cvs.findFileNamesByIdIn(cvIds).forEach(cv -> cvNameById.put(cv.getId(), cv.getOriginalFilename()));
        }
        Map<Long, CandidateUpskillingPlan> planByApplicationId = new HashMap<>();
        upskillingPlans.findByApplicationIdIn(applicationIds)
                .forEach(plan -> planByApplicationId.put(plan.getApplicationId(), plan));
        Map<Long, List<Interview>> interviewsByApplicationId = new HashMap<>();
        interviews.findByApplicationIdInOrderByScheduledAtAsc(applicationIds)
                .forEach(interview -> interviewsByApplicationId
                        .computeIfAbsent(interview.getApplicationId(), ignored -> new ArrayList<>()).add(interview));
        Map<Long, Integer> rejectionCountByEmployeeId = new HashMap<>();
        apps.countByEmployeeIdsAndStatus(employeeIds, "REJECTED")
                .forEach(count -> rejectionCountByEmployeeId.put(count.getEmployeeId(), count.getTotal().intValue()));

        LocalDateTime now = LocalDateTime.now();
        return records.stream().map(application -> {
            CandidateUpskillingPlan plan = planByApplicationId.get(application.getId());
            int totalRejections = plan != null && plan.getRejectionCount() != null
                    ? plan.getRejectionCount()
                    : rejectionCountByEmployeeId.getOrDefault(application.getEmployeeId(), 0);
            return view(application, jobById.get(application.getJobId()),
                    employeeById.get(application.getEmployeeId()), cvNameById.get(application.getCvId()),
                    interviewsByApplicationId.getOrDefault(application.getId(), List.of()), plan, totalRejections, now);
        }).toList();
    }

    private ApplicationView view(Application a, JobPosting job, User employee, String cvFilename,
            List<Interview> scheduled, CandidateUpskillingPlan plan, int totalRejections, LocalDateTime now) {
        List<InterviewView> ivs = scheduled.stream()
                .map(i -> new InterviewView(i.getId(), i.getScheduledAt(), i.getMode(),
                        i.getLocationOrLink(), i.getNotes()))
                .toList();

        LocalDateTime rejectedAt = plan != null ? plan.getRejectedAt()
                : ("REJECTED".equals(a.getStatus()) ? a.getUpdatedAt() : null);
        LocalDateTime cooldownUntil = plan != null ? plan.getCooldownUntil() : null;

        boolean inCooldown = "REJECTED".equals(a.getStatus()) && !a.isCooldownClearedByAdmin()
                && cooldownUntil != null && cooldownUntil.isAfter(now);
        boolean canReapply = "REJECTED".equals(a.getStatus()) && !inCooldown;

        return new ApplicationView(
                a.getId(),
                a.getJobId(),
                job == null ? "Unknown job" : job.getTitle(),
                a.getEmployeeId(),
                employee == null ? "Unknown candidate" : employee.getName(),
                employee == null ? "" : employee.getEmail(),
                employee == null
                        ? ""
                        : ((employee.getCountryCode() == null ? "" : employee.getCountryCode() + " ")
                                + (employee.getPhoneNumber() == null ? "" : employee.getPhoneNumber())).trim(),
                a.getCvId(),
                cvFilename != null ? cvFilename
                        : (a.getCvFilenameSnapshot() == null ? "CV" : a.getCvFilenameSnapshot()),
                a.getCoverLetter(),
                a.getAvailableFrom(),
                a.getStatus(),
                a.getAtsScore(),
                a.getAtsMatchedSkills(),
                a.getAtsMissingSkills(),
                a.getRecruiterRemarks(),
                a.getAppliedAt(),
                a.getUpdatedAt(),
                ivs,
                totalRejections,
                rejectedAt,
                cooldownUntil,
                cooldownUntil == null ? null : cooldownUntil.atOffset(java.time.ZoneOffset.ofHoursMinutes(5, 30)).toString(),
                inCooldown,
                a.isCooldownClearedByAdmin(),
                canReapply,
                plan != null ? plan.getAiFeedback() : null,
                plan != null ? plan.getRoadmapText() : null,
                plan != null ? plan.getYoutubeLinksJson() : "[]",
                plan != null ? plan.getCertificationsJson() : "[]",
                List.of(),
                List.of());
    }

    private void archiveAttempt(Application application) {
        ApplicationAttempt attempt = new ApplicationAttempt();
        attempt.setApplicationId(application.getId());
        attempt.setAttemptNumber((int) attempts.countByApplicationId(application.getId()) + 1);
        attempt.setStatus(application.getStatus());
        attempt.setAtsScore(application.getAtsScore());
        attempt.setAtsMatchedSkills(application.getAtsMatchedSkills());
        attempt.setAtsMissingSkills(application.getAtsMissingSkills());
        attempt.setCvFilename(application.getCvId() == null ? application.getCvFilenameSnapshot()
                : cvs.findById(application.getCvId()).map(Cv::getOriginalFilename)
                        .orElse(application.getCvFilenameSnapshot()));
        attempt.setAppliedAt(application.getAppliedAt());
        attempt.setUpdatedAt(application.getUpdatedAt());
        attempt.setRecruiterRemarks(application.getRecruiterRemarks());
        upskillingPlans.findByApplicationId(application.getId())
                .map(CandidateUpskillingPlan::getCooldownUntil).ifPresent(attempt::setCooldownUntil);
        attempts.save(attempt);
    }
}
