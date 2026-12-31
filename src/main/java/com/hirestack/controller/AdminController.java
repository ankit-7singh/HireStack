//AdminController.java
package com.hirestack.controller;

import com.hirestack.dto.*;
import com.hirestack.entity.Application;
import com.hirestack.entity.AuditLog;
import com.hirestack.entity.EmployeeProfile;
import com.hirestack.entity.JobPosting;
import com.hirestack.entity.User;
import com.hirestack.repository.AuditLogRepository;
import com.hirestack.repository.EmployeeProfileRepository;
import com.hirestack.repository.UserRepository;
import com.hirestack.service.AdminService;
import com.hirestack.service.ApplicationService;
import com.hirestack.service.CvStorageService;
import com.hirestack.service.EmailService;
import com.hirestack.service.JobService;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final AdminService admin;
    private final AuditLogRepository audit;
    private final ApplicationService applications;
    private final JobService jobs;
    private final CvStorageService cvs;
    private final UserRepository users;
    private final EmployeeProfileRepository profiles;
    private final EmailService email;

    public AdminController(
            AdminService admin,
            AuditLogRepository audit,
            ApplicationService applications,
            JobService jobs,
            CvStorageService cvs,
            UserRepository users,
            EmployeeProfileRepository profiles,
            EmailService email) {

        this.admin = admin;
        this.audit = audit;
        this.applications = applications;
        this.jobs = jobs;
        this.cvs = cvs;
        this.users = users;
        this.profiles = profiles;
        this.email = email;
    }

    @GetMapping("/users")
    public List<AdminUserResponse> users() {
        return admin.users()
                .stream()
                .map(AdminUserResponse::of)
                .toList();
    }

    @GetMapping("/users/{id}/profile")
    public CandidateProfileResponse userProfile(@PathVariable Long id) {
        User user = users.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + id));
        EmployeeProfile profile = profiles.findById(id).orElse(null);
        return CandidateProfileResponse.of(user, profile);
    }

    @PostMapping("/users")
    public AdminUserResponse create(
            @Valid @RequestBody AdminUserRequest r,
            Authentication authentication) {

        Long actorId = currentUserId(authentication);

        User created = admin.create(
                actorId,
                r.name(),
                r.email(),
                r.password(),
                r.countryCode(),
                r.phoneNumber(),
                r.role()
        );

        try {
            email.notifyAccountCreated(created, r.role(), true);
        } catch (Exception ex) {
            System.err.println("Admin user created, but welcome email failed: " + ex.getMessage());
        }

        return AdminUserResponse.of(created);
    }

    @PostMapping("/users/{id}/status")
    public void status(
            @PathVariable Long id,
            @RequestParam String value,
            Authentication authentication) {

        admin.setStatus(currentUserId(authentication), id, value);
    }

    @PostMapping("/users/{id}/role")
    public AdminUserResponse role(
            @PathVariable Long id,
            @RequestParam String value,
            Authentication authentication) {

        return AdminUserResponse.of(
                admin.setRole(currentUserId(authentication), id, value)
        );
    }

    @DeleteMapping("/users/{id}")
    public ResponseEntity<Void> deleteUser(
            @PathVariable Long id,
            Authentication authentication) {

        admin.deleteUser(currentUserId(authentication), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/audit")
    public Object logs(
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String entityType,
            @RequestParam(required = false) String accountEmail,
            @RequestParam(defaultValue = "CONTAINS") String accountMatch,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false) Integer page) {

        LocalDateTime fromDate = parseFrom(from);
        LocalDateTime toDate = parseTo(to);
        String emailSearch = blankToNull(accountEmail);
        String emailMatch = normalizeAccountMatch(accountMatch);
        if (useDefaultAuditWindow(from, to, action, entityType, emailSearch)) {
            fromDate = LocalDateTime.now().minusHours(24);
        }

        String normalizedAction = blankToNull(action);
        String normalizedEntityType = blankToNull(entityType);
        if (emailSearch != null && "EQUALS".equals(emailMatch)) {
            User affectedAccount = users.findByEmail(emailSearch.toLowerCase(Locale.ROOT)).orElse(null);
            if (affectedAccount == null) {
                return page == null ? List.of() : new AuditLogBatch(List.of(), false);
            }
            if (page != null) {
                Slice<AuditLog> results = audit.findFilteredForAccountPage(
                        affectedAccount.getId(),
                        normalizedAction,
                        normalizedEntityType,
                        fromDate,
                        toDate,
                        PageRequest.of(Math.max(0, page), 12)
                );
                enrichAuditLogs(results.getContent());
                return new AuditLogBatch(results.getContent(), results.hasNext());
            }
            List<AuditLog> accountLogs = audit.findFilteredForAccount(
                    affectedAccount.getId(), normalizedAction, normalizedEntityType, fromDate, toDate);
            enrichAuditLogs(accountLogs);
            return accountLogs;
        }

        if (page != null) {
            Slice<AuditLog> results = audit.findFilteredPage(
                    normalizedAction,
                    normalizedEntityType,
                    emailSearch,
                    emailMatch,
                    fromDate,
                    toDate,
                    PageRequest.of(Math.max(0, page), 12)
            );
            enrichAuditLogs(results.getContent());
            return new AuditLogBatch(results.getContent(), results.hasNext());
        }

        List<AuditLog> logs = audit.findFiltered(
                normalizedAction,
                normalizedEntityType,
                emailSearch,
                emailMatch,
                fromDate,
                toDate
        );

        enrichAuditLogs(logs);
        return logs;
    }

    public record AuditLogBatch(List<AuditLog> items, boolean hasMore) {}

    @GetMapping("/audit/export")
    public ResponseEntity<byte[]> exportAudit(
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String entityType,
            @RequestParam(required = false) String accountEmail,
            @RequestParam(defaultValue = "CONTAINS") String accountMatch,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to) {

        LocalDateTime fromDate = parseFrom(from);
        LocalDateTime toDate = parseTo(to);
        String emailSearch = blankToNull(accountEmail);
        String emailMatch = normalizeAccountMatch(accountMatch);
        if (useDefaultAuditWindow(from, to, action, entityType, emailSearch)) {
            fromDate = LocalDateTime.now().minusHours(24);
        }

        String normalizedAction = blankToNull(action);
        String normalizedEntityType = blankToNull(entityType);
        List<AuditLog> logs;
        if (emailSearch != null && "EQUALS".equals(emailMatch)) {
            User affectedAccount = users.findByEmail(emailSearch.toLowerCase(Locale.ROOT)).orElse(null);
            logs = affectedAccount == null
                    ? List.of()
                    : audit.findFilteredForAccount(
                            affectedAccount.getId(), normalizedAction, normalizedEntityType, fromDate, toDate);
        } else {
            logs = audit.findFiltered(
                    normalizedAction,
                    normalizedEntityType,
                    emailSearch,
                    emailMatch,
                    fromDate,
                    toDate
            );
        }

        enrichAuditLogs(logs);

        StringBuilder csv = new StringBuilder();
        csv.append("Date & Time,Performed By,Performed By Email,Action,Affected Account,Affected Account Email,Entity,Entity ID,IP Address,Details\n");

        for (AuditLog log : logs) {
            csv.append(csv(log.getCreatedAt())).append(',')
               .append(csv(log.getActorName())).append(',')
               .append(csv(log.getActorEmail())).append(',')
               .append(csv(log.getAction())).append(',')
               .append(csv(log.getAffectedAccountName())).append(',')
               .append(csv(log.getAffectedAccountEmail())).append(',')
               .append(csv(log.getEntityType())).append(',')
               .append(csv(log.getEntityId())).append(',')
               .append(csv(log.getIpAddress())).append(',')
               .append(csv(log.getDescription())).append('\n');
        }

        byte[] data = csv.toString().getBytes(StandardCharsets.UTF_8);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("text/csv; charset=UTF-8"));
        headers.setContentDisposition(ContentDisposition.attachment().filename("hirestack-audit.csv").build());

        return ResponseEntity.ok().headers(headers).body(data);
    }

    @GetMapping("/jobs")
    public List<JobPosting> allJobs() {
        return jobs.allJobs();
    }

    @GetMapping("/jobs/{id}")
    public JobPosting job(@PathVariable Long id) {
        return jobs.get(id);
    }

    @PutMapping("/jobs/{id}")
    public JobPosting updateJob(
            @PathVariable Long id,
            @Valid @RequestBody JobRequest r,
            Authentication authentication) {

        return jobs.adminUpdate(id, r, currentUserId(authentication));
    }

    @PostMapping("/jobs/{id}/close")
    public void closeJob(
            @PathVariable Long id,
            Authentication authentication) {

        jobs.adminClose(id, currentUserId(authentication));
    }

    @GetMapping("/applications")
    public List<ApplicationView> applications() {
        return applications.all();
    }

    @GetMapping("/applications/{id}")
    public ApplicationView application(@PathVariable Long id) {
        return applications.getForAdmin(id);
    }

    @GetMapping("/applications/{id}/cv")
    public ResponseEntity<byte[]> applicationCv(@PathVariable Long id) throws Exception {
        CvDownload download = applications.cvForAdmin(id, cvs);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(
                ContentDisposition.inline()
                .filename(download.filename() == null ? "candidate-cv.pdf" : download.filename())
                        .build()
        );

        return ResponseEntity.ok().headers(headers).body(download.content());
    }

    @DeleteMapping("/applications/{id}")
    public ResponseEntity<Void> deleteApplication(
            @PathVariable Long id,
            Authentication authentication) {

        applications.deleteForAdmin(id, currentUserId(authentication));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/applications/{id}/status")
    public Application updateApplicationStatus(
            @PathVariable Long id,
            @RequestBody StatusRequest request,
            Authentication authentication) {

        return applications.adminChange(id, currentUserId(authentication), request.status(), request.note());
    }

    @PostMapping("/applications/{id}/clear-cooldown")
    public ApplicationView clearApplicationCooldown(
            @PathVariable Long id,
            Authentication authentication) {

        return applications.clearCooldown(id, currentUserId(authentication));
    }

    private Long currentUserId(Authentication authentication) {
        return admin.userId(authentication.getName());
    }

    private void enrichAuditLogs(List<AuditLog> logs) {
        Set<Long> userIds = new HashSet<>();
        for (AuditLog log : logs) {
            if (log.getActorId() != null) {
                userIds.add(log.getActorId());
            }
            if (log.getEntityId() != null && "USER".equalsIgnoreCase(log.getEntityType())) {
                userIds.add(log.getEntityId());
            }
        }

        if (userIds.isEmpty()) return;

        Map<Long, User> userById = users.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));
        for (AuditLog log : logs) {
            User actor = userById.get(log.getActorId());
            if (actor != null) {
                log.setActorName(actor.getName());
                log.setActorEmail(actor.getEmail());
            }

            if (log.getEntityId() != null && "USER".equalsIgnoreCase(log.getEntityType())) {
                User affectedAccount = userById.get(log.getEntityId());
                if (affectedAccount != null) {
                    log.setAffectedAccountName(affectedAccount.getName());
                    log.setAffectedAccountEmail(affectedAccount.getEmail());
                }
            }
        }
    }

    private LocalDateTime parseFrom(String value) {
        if (value == null || value.isBlank()) return null;
        return LocalDate.parse(value).atStartOfDay();
    }

    private LocalDateTime parseTo(String value) {
        if (value == null || value.isBlank()) return null;
        return LocalDate.parse(value).plusDays(1).atStartOfDay();
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private boolean useDefaultAuditWindow(
            String from,
            String to,
            String action,
            String entityType,
            String accountEmail) {
        return (from == null || from.isBlank())
                && (to == null || to.isBlank())
                && blankToNull(action) == null
                && blankToNull(entityType) == null
                && accountEmail == null;
    }

    private String normalizeAccountMatch(String value) {
        if (value == null) return "EQUALS";
        return switch (value.trim().toUpperCase(Locale.ROOT)) {
            case "STARTS_WITH", "CONTAINS" -> value.trim().toUpperCase(Locale.ROOT);
            default -> "EQUALS";
        };
    }

    private String csv(Object value) {
        if (value == null) return "";
        String text = String.valueOf(value);
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }
}
