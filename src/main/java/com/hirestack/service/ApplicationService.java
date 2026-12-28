//ApplicationService.java
package com.hirestack.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hirestack.dto.ApplicationView;
import com.hirestack.dto.InterviewView;
import com.hirestack.entity.*;
import com.hirestack.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class ApplicationService {
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd MMM yyyy");

    private final ApplicationRepository apps;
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

    public List<ApplicationView> forJob(Long jobId, Long recruiterId) {
        JobPosting job = jobs.findByIdAndRecruiterId(jobId, recruiterId)
                .orElseThrow(() -> new NoSuchElementException("Job not found"));
        return apps.findByJobIdOrderByAppliedAtDesc(job.getId())
                .stream().map(this::view).toList();
    }

    public List<ApplicationView> all() {
        return apps.findAll().stream()
                .sorted(Comparator.comparing(Application::getAppliedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .map(this::view).toList();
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

        boolean hasActiveApplication = apps.findByEmployeeIdOrderByAppliedAtDesc(employeeId)
                .stream()
                .anyMatch(existing -> existing.getJobId().equals(jobId)
                        && !Set.of("REJECTED", "WITHDRAWN").contains(existing.getStatus()));
        if (hasActiveApplication) {
            throw new IllegalArgumentException("You already applied for this job");
        }

        LocalDateTime now = LocalDateTime.now();
        Optional<CandidateUpskillingPlan> activeCooldown = upskillingPlans
                .findTopByEmployeeIdAndCooldownUntilAfterOrderByCooldownUntilDesc(employeeId, now);

        if (activeCooldown.isPresent()) {
            LocalDateTime until = activeCooldown.get().getCooldownUntil();
            long remainingDays = Math.max(1, Duration.between(now, until).toDays() + 1);
            throw new IllegalArgumentException(
                    "Your profile is currently in an upskilling cooldown period (" + remainingDays
                            + " day(s) remaining). You will be eligible to re-apply on "
                            + until.format(DATE_FMT) + ".");
        }

        Cv cv = cvs.findByIdAndEmployeeId(cvId, employeeId)
                .orElseThrow(() -> new NoSuchElementException("CV not found"));

        Application a = new Application();
        a.setJobId(jobId);
        a.setEmployeeId(employeeId);
        a.setCvId(cvId);
        a.setCoverLetter(coverLetter);
        a.setAvailableFrom(availableFrom);
        a.setStatus("ATS_SCREENING");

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
        addHistory(saved, null, "ATS_SCREENING", employeeId,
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
        List<CandidateUpskillingPlan> plans = upskillingPlans
                .findByEmployeeIdOrderByRejectedAtDesc(app.getEmployeeId());
        LocalDateTime now = LocalDateTime.now();
        for (CandidateUpskillingPlan plan : plans) {
            if (plan.getCooldownUntil() != null && plan.getCooldownUntil().isAfter(now)) {
                plan.setCooldownUntil(null);
                upskillingPlans.save(plan);
            }
        }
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

    public byte[] cvForRecruiter(Long applicationId, Long recruiterId, CvStorageService storage)
            throws java.io.IOException {
        Application a = application(applicationId);
        jobs.findByIdAndRecruiterId(a.getJobId(), recruiterId)
                .orElseThrow(() -> new NoSuchElementException("Application not found"));
        return storage.readStored(a.getCvId());
    }

    public byte[] cvForAdmin(Long applicationId, CvStorageService storage) throws java.io.IOException {
        return storage.readStored(application(applicationId).getCvId());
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

        int rejectionCount = (int) Math.max(1,
                apps.countByEmployeeIdAndStatus(app.getEmployeeId(), "REJECTED"));
        int cooldownDays = rejectionCount >= threshold ? longDays : shortDays;

        JobPosting job = jobs.findById(app.getJobId()).orElse(null);
        double score = app.getAtsScore() != null ? app.getAtsScore().doubleValue() : 0.0;
        List<String> missingSkills = parseList(app.getAtsMissingSkills());

        AiUpskillingService.GeneratedPlan generated = aiUpskilling.generatePlan(
                job, score, passThreshold, missingSkills, rejectionCount, cooldownDays);

        LocalDateTime now = LocalDateTime.now();
        CandidateUpskillingPlan plan = upskillingPlans.findByApplicationId(app.getId())
                .orElseGet(CandidateUpskillingPlan::new);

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
        Cv cv = cvs.findById(a.getCvId()).orElse(null);

        List<InterviewView> ivs = interviews.findByApplicationIdOrderByScheduledAtAsc(a.getId()).stream()
                .map(i -> new InterviewView(i.getId(), i.getScheduledAt(), i.getMode(),
                        i.getLocationOrLink(), i.getNotes()))
                .toList();

        CandidateUpskillingPlan plan = upskillingPlans.findByApplicationId(a.getId()).orElse(null);
        int totalRejections = (int) apps.countByEmployeeIdAndStatus(a.getEmployeeId(), "REJECTED");

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime rejectedAt = plan != null ? plan.getRejectedAt()
                : ("REJECTED".equals(a.getStatus()) ? a.getUpdatedAt() : null);
        LocalDateTime cooldownUntil = plan != null ? plan.getCooldownUntil() : null;

        if (cooldownUntil == null) {
            cooldownUntil = upskillingPlans
                    .findTopByEmployeeIdAndCooldownUntilAfterOrderByCooldownUntilDesc(a.getEmployeeId(), now)
                    .map(CandidateUpskillingPlan::getCooldownUntil)
                    .orElse(null);
        }
        boolean inCooldown = cooldownUntil != null && cooldownUntil.isAfter(now);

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
                cv == null ? "CV" : cv.getOriginalFilename(),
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
                inCooldown,
                plan != null ? plan.getAiFeedback() : null,
                plan != null ? plan.getRoadmapText() : null,
                plan != null ? plan.getYoutubeLinksJson() : "[]",
                plan != null ? plan.getCertificationsJson() : "[]");
    }
}