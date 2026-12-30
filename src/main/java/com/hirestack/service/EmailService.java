// EmailService.java
package com.hirestack.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hirestack.entity.Application;
import com.hirestack.entity.CandidateUpskillingPlan;
import com.hirestack.entity.JobPosting;
import com.hirestack.entity.User;
import com.hirestack.repository.JobPostingRepository;
import com.hirestack.repository.UserRepository;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Service
public class EmailService {

    private final JavaMailSender mailSender;
    private final UserRepository users;
    private final JobPostingRepository jobs;
    private final ObjectMapper mapper = new ObjectMapper();

    @Value("${hirestack.mail.from:no-reply@hirestack.local}")
    private String fromAddress;

    @Value("${hirestack.mail.from-name:HireStack Recruitment}")
    private String fromName;

    @Value("${hirestack.app.base-url}")
    private String baseUrl;

    public EmailService(
            JavaMailSender mailSender,
            UserRepository users,
            JobPostingRepository jobs) {

        this.mailSender = mailSender;
        this.users = users;
        this.jobs = jobs;
    }

    public void sendRegistrationOtp(String to, String name, String otp) {
        String html = """
                <!DOCTYPE html>
                <html><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width, initial-scale=1.0"></head>
                <body style="margin:0;padding:24px;background:#f4f6f8;font-family:Arial,Helvetica,sans-serif;color:#1f2937;">
                  <table width="100%%" cellpadding="0" cellspacing="0" border="0"><tr><td align="center">
                    <table width="100%%" cellpadding="0" cellspacing="0" border="0" style="max-width:560px;background:#ffffff;border:1px solid #e5e7eb;">
                      <tr><td style="padding:32px;">
                        <h1 style="margin:0 0 18px;font-size:22px;color:#111827;">Verify your email</h1>
                        <p style="font-size:14px;line-height:1.6;">Hi %s, enter this code in HireStack to finish creating your account:</p>
                        <p style="margin:24px 0;padding:16px;background:#f3f6fc;text-align:center;font-size:30px;font-weight:700;letter-spacing:8px;color:#2255d6;">%s</p>
                        <p style="font-size:13px;color:#6b7280;">This code expires in 10 minutes. If you did not request it, you can ignore this email.</p>
                      </td></tr>
                      %s
                    </table>
                  </td></tr></table>
                </body></html>
                """.formatted(escapeHtml(name), escapeHtml(otp), EmailFooter.MARKER);
        // OTP signup must know whether delivery succeeded before telling the
        // user to enter a code. Keep this send synchronous so SMTP failures
        // reach AuthController; welcome emails retain their existing async flow.
        send("REGISTRATION_OTP", to, "Your HireStack email verification code", html);
    }

    /**
     * Dispatches the formatted welcome email asynchronously so registration and admin creation respond immediately.
     */
    @Async("emailTaskExecutor")
    public void notifyAccountCreatedAsync(
            User user,
            String roleLabel,
            boolean createdByAdmin) {
        try {
            notifyAccountCreated(user, roleLabel, createdByAdmin);
        } catch (Exception ex) {
            System.err.println("Async welcome email failed for "
                    + (user != null ? user.getEmail() : "unknown")
                    + ": " + ex.getMessage());
        }
    }

    /**
     * Sends a formatted welcome email when a new account is created.
     */
    public void notifyAccountCreated(
            User user,
            String roleLabel,
            boolean createdByAdmin) {

        if (user == null || user.getEmail() == null || user.getEmail().isBlank()) {
            return;
        }

        String candidateName = safe(user.getName());
        String roleText = (roleLabel == null || roleLabel.isBlank()) ? "EMPLOYEE" : roleLabel.trim();
        String loginUrl = baseUrl + "/login.html";

        String intro = createdByAdmin
                ? "An administrator has created a <strong>HireStack</strong> account for you with the role <strong>" + escapeHtml(roleText) + "</strong>."
                : "Thank you for registering with <strong>HireStack</strong>. Your account is now active with the role <strong>" + escapeHtml(roleText) + "</strong>.";

        String nextSteps = createdByAdmin
                ? "Please sign in to review your account details and update your password if a temporary password was issued."
                : "Next steps: complete your profile, upload your latest CV, and start applying to open roles.";

        String subject = "Welcome to HireStack - Your account is ready";

        String html = """
                <!DOCTYPE html>
                <html>
                <head>
                    <meta charset="UTF-8">
                    <meta name="viewport" content="width=device-width, initial-scale=1.0">
                    <meta name="color-scheme" content="light">
                    <meta name="supported-color-schemes" content="light">
                    <style>
                        :root { color-scheme: light; }
                        body { background-color: #f4f6f8 !important; color: #1f2937 !important; }
                        .hirestack-header { background-color: #111827 !important; color: #ffffff !important; }
                        .hirestack-header-subtitle { color: #d1d5db !important; }
                        .cta-button {
                            display: inline-block;
                            padding: 12px 22px;
                            background-color: #111827;
                            color: #ffffff !important;
                            text-decoration: none;
                            border-radius: 6px;
                            font-size: 14px;
                            font-weight: 600;
                        }
                    </style>
                </head>
                <body style="margin:0;padding:0;background:#f4f6f8;font-family:Arial,Helvetica,sans-serif;color:#1f2937;">
                <table width="100%%" cellpadding="0" cellspacing="0" border="0" style="background:#f4f6f8;padding:32px 12px;">
                    <tr>
                        <td align="center">
                            <table width="620" cellpadding="0" cellspacing="0" border="0" style="max-width:620px;width:100%%;background:#ffffff;border-radius:12px;overflow:hidden;border:1px solid #e5e7eb;">
                                <tr>
                                    <td class="hirestack-header" bgcolor="#111827" style="padding:24px 32px;background-color:#111827 !important;color:#ffffff !important;">
                                        <div style="margin-bottom:8px;">
                                            <img src="cid:hirestackLogo" alt="HireStack" width="150" style="display:block;width:150px;max-width:150px;height:auto;border:0;">
                                        </div>
                                        <div class="hirestack-header-subtitle" style="margin-top:5px;font-size:13px;color:#d1d5db !important;">
                                            Recruitment Management Platform
                                        </div>
                                    </td>
                                </tr>
                                <tr>
                                    <td style="padding:36px 32px;">
                                        <p style="margin:0 0 20px;font-size:16px;">Hi %s,</p>
                                        <h1 style="margin:0 0 16px;font-size:22px;color:#111827;">Welcome to HireStack</h1>
                                        <p style="margin:0 0 24px;line-height:1.7;color:#4b5563;">%s</p>
                                        <table width="100%%" cellpadding="0" cellspacing="0" border="0" style="background:#f9fafb;border:1px solid #e5e7eb;border-radius:8px;margin-bottom:24px;">
                                            <tr>
                                                <td style="padding:14px 16px;font-size:13px;color:#6b7280;width:40%%;">Email</td>
                                                <td style="padding:14px 16px;font-size:14px;font-weight:600;color:#111827;">%s</td>
                                            </tr>
                                            <tr>
                                                <td style="padding:14px 16px;font-size:13px;color:#6b7280;border-top:1px solid #e5e7eb;">Role</td>
                                                <td style="padding:14px 16px;border-top:1px solid #e5e7eb;">
                                                    <span style="display:inline-block;padding:6px 12px;border-radius:20px;background:#eef2ff;color:#3730a3;font-size:12px;font-weight:700;">%s</span>
                                                </td>
                                            </tr>
                                        </table>
                                        <div style="margin:0 0 24px;">
                                            <a href="%s" class="cta-button" style="display:inline-block;padding:12px 22px;background-color:#111827;color:#ffffff !important;text-decoration:none;border-radius:6px;font-size:14px;font-weight:600;">
                                                Sign in to HireStack
                                            </a>
                                        </div>
                                        <p style="margin:0;line-height:1.7;color:#4b5563;">%s</p>
                                    </td>
                                </tr>
                                %s
                            </table>
                        </td>
                    </tr>
                </table>
                </body>
                </html>
                """
                .formatted(
                        candidateName,
                        intro,
                        escapeHtml(user.getEmail()),
                        escapeHtml(roleText),
                        escapeHtml(loginUrl),
                        nextSteps,
                        EmailFooter.MARKER
                );

        send("ACCOUNT_CREATED", user.getEmail(), subject, html);
    }

    /**
     * Sends an application status notification.
     */
    public void notifyApplication(
            Application application,
            String status) {

        users.findById(application.getEmployeeId())
                .ifPresent(user -> {

                    String candidateName = safe(user.getName());

                    String jobTitle = jobs.findById(application.getJobId())
                            .map(JobPosting::getTitle)
                            .map(this::safe)
                            .orElse("Job opportunity");

                    String subject = buildApplicationSubject(
                            jobTitle,
                            status);

                    String html = buildApplicationEmail(
                            candidateName,
                            jobTitle,
                            application,
                            status);

                    send(
                            "APPLICATION_" + status,
                            user.getEmail(),
                            subject,
                            html);
                });
    }

    /**
     * Sends an AI-enriched rejection email with upskilling roadmap, training links, certifications, and cooldown date.
     */
    public void notifyAiRejection(
            Application application,
            CandidateUpskillingPlan plan,
            double passThreshold) {

        users.findById(application.getEmployeeId()).ifPresent(user -> {
            String candidateName = safe(user.getName());
            String jobTitle = jobs.findById(application.getJobId())
                    .map(JobPosting::getTitle)
                    .map(this::safe)
                    .orElse("Job opportunity");

            String subject = "Application update & Upskilling Plan - " + jobTitle + " | HireStack";
            String html = buildAiRejectionEmail(candidateName, jobTitle, application, plan, passThreshold);

            send("APPLICATION_REJECTED", user.getEmail(), subject, html);
        });
    }

    private String buildAiRejectionEmail(
            String candidateName,
            String jobTitle,
            Application app,
            CandidateUpskillingPlan plan,
            double passThreshold) {

        String scoreText = app.getAtsScore() != null
                ? String.format("%.2f%%", app.getAtsScore().doubleValue())
                : "N/A";
        String matchedHtml = renderSkillChips(parseJsonStrings(app.getAtsMatchedSkills()), "#ecfdf5", "#065f46");
        String missingHtml = renderSkillChips(parseJsonStrings(app.getAtsMissingSkills()), "#fef2f2", "#991b1b");

        String feedback = plan != null && plan.getAiFeedback() != null
                ? escapeHtml(plan.getAiFeedback())
                : "We encourage you to strengthen the missing skills highlighted below before re-applying.";

        String roadmapHtml = plan != null && plan.getRoadmapText() != null
                ? escapeHtml(plan.getRoadmapText()).replace("\n", "<br>")
                : "Focus on hands-on projects covering the missing skills above.";

        String youtubeHtml = renderYoutubeList(plan != null ? plan.getYoutubeLinksJson() : "[]");
        String certsHtml = renderCertList(parseJsonStrings(plan != null ? plan.getCertificationsJson() : "[]"));

        String cooldownDate = (plan != null && plan.getCooldownUntil() != null)
                ? plan.getCooldownUntil().format(DateTimeFormatter.ofPattern("dd MMM yyyy"))
                : "After upskilling";

        return """
                <!DOCTYPE html>
                <html>
                <head><meta charset="UTF-8"><meta name="viewport" content="width=device-width, initial-scale=1.0"></head>
                <body style="margin:0;padding:24px;background:#f4f6f8;font-family:Arial,Helvetica,sans-serif;color:#1f2937;">
                  <table width="100%%" cellpadding="0" cellspacing="0" style="max-width:640px;margin:0 auto;background:#ffffff;border-radius:10px;overflow:hidden;border:1px solid #e5e7eb;">
                    <tr>
                      <td style="background:#111827;color:#ffffff;padding:24px 32px;">
                        <div style="margin-bottom:8px;">
                          <img src="cid:hirestackLogo" alt="HireStack" width="150" style="display:block;width:150px;max-width:150px;height:auto;border:0;">
                        </div>
                        <h2 style="margin:0;font-size:20px;">HireStack · Career Feedback</h2>
                        <p style="margin:6px 0 0;color:#d1d5db;font-size:13px;">Personalized Screening Summary &amp; Upskilling Roadmap</p>
                      </td>
                    </tr>
                    <tr>
                      <td style="padding:28px 32px;line-height:1.6;font-size:14px;">
                        <p style="margin:0 0 16px;">Hi <strong>%s</strong>,</p>
                        <p style="margin:0 0 18px;">Thank you for applying for <strong>%s</strong> (Application #%s). At this time, your profile did not meet the screening benchmark, so we have generated a personalized upskilling roadmap to help you succeed next time.</p>

                        <table width="100%%" cellpadding="0" cellspacing="0" style="background:#f9fafb;border:1px solid #e5e7eb;border-radius:8px;margin-bottom:20px;">
                          <tr>
                            <td style="padding:12px 16px;font-size:13px;color:#6b7280;">ATS Match Score</td>
                            <td style="padding:12px 16px;font-weight:700;color:#111827;">%s (Threshold: %.0f%%)</td>
                          </tr>
                          <tr>
                            <td style="padding:12px 16px;font-size:13px;color:#6b7280;border-top:1px solid #e5e7eb;">Next Eligible Re-Apply Date</td>
                            <td style="padding:12px 16px;font-weight:700;color:#b45309;border-top:1px solid #e5e7eb;">%s</td>
                          </tr>
                        </table>

                        <h3 style="margin:0 0 8px;font-size:15px;color:#111827;">Matched Skills</h3>
                        <div style="margin-bottom:14px;">%s</div>

                        <h3 style="margin:0 0 8px;font-size:15px;color:#111827;">Missing Skills to Prioritize</h3>
                        <div style="margin-bottom:20px;">%s</div>

                        <div style="background:#eef2ff;border-left:4px solid #4f46e5;padding:14px 16px;border-radius:6px;margin-bottom:20px;">
                          <strong style="color:#312e81;">AI Career Coach Feedback</strong>
                          <p style="margin:6px 0 0;color:#1e1b4b;">%s</p>
                        </div>

                        <h3 style="margin:0 0 8px;font-size:15px;color:#111827;">Recommended Learning Roadmap</h3>
                        <p style="margin:0 0 20px;background:#f9fafb;padding:14px 16px;border-radius:6px;border:1px solid #e5e7eb;">%s</p>

                        <h3 style="margin:0 0 8px;font-size:15px;color:#111827;">Recommended Training (YouTube, Social Media &amp; Official Sites)</h3>
                        <ul style="margin:0 0 20px;padding-left:20px;">%s</ul>

                        <h3 style="margin:0 0 8px;font-size:15px;color:#111827;">Suggested Certifications</h3>
                        <ul style="margin:0 0 20px;padding-left:20px;">%s</ul>

                        <p style="margin:0;color:#4b5563;">Once you complete these modules and update your CV, we look forward to welcoming your next application on or after <strong>%s</strong>.</p>
                      </td>
                    </tr>
                    %s
                  </table>
                </body>
                </html>
                """.formatted(
                candidateName,
                jobTitle,
                app.getId(),
                scoreText,
                passThreshold,
                cooldownDate,
                matchedHtml,
                missingHtml,
                feedback,
                roadmapHtml,
                youtubeHtml,
                certsHtml,
                cooldownDate,
                EmailFooter.MARKER
        );
    }

    private List<String> parseJsonStrings(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return mapper.readValue(json, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            return List.of();
        }
    }

    private String renderSkillChips(List<String> skills, String bg, String color) {
        if (skills.isEmpty()) return "<span style=\"color:#6b7280;font-size:13px;\">None listed</span>";
        StringBuilder sb = new StringBuilder();
        for (String s : skills) {
            sb.append("<span style=\"display:inline-block;margin:3px 6px 3px 0;padding:4px 10px;border-radius:16px;background:")
              .append(bg).append(";color:").append(color).append(";font-size:12px;font-weight:600;\">")
              .append(escapeHtml(s)).append("</span>");
        }
        return sb.toString();
    }

    private String renderYoutubeList(String json) {
        try {
            List<?> rawList = mapper.readValue(json, List.class);
            if (rawList == null || rawList.isEmpty()) {
                return "<li>Explore official documentation and YouTube tutorials for the missing skills.</li>";
            }
            StringBuilder sb = new StringBuilder();
            for (Object entry : rawList) {
                if (!(entry instanceof Map<?, ?> item)) {
                    continue;
                }
                Object platformObj = item.get("platform");
                Object titleObj = item.get("title");
                Object urlObj = item.get("url");

                String platform = platformObj == null ? "Training" : String.valueOf(platformObj).trim();
                String title = titleObj == null ? "Tutorial" : String.valueOf(titleObj).trim();
                String rawUrl = urlObj == null ? "" : String.valueOf(urlObj).trim();

                String safeUrl = buildTrainingSearchUrl(platform, title, rawUrl);

                sb.append("<li style=\"margin-bottom:8px;\">")
                  .append("<span style=\"display:inline-block;padding:2px 8px;margin-right:6px;border-radius:4px;background:#e0e7ff;color:#3730a3;font-size:11px;font-weight:700;\">")
                  .append(escapeHtml(platform)).append("</span>")
                  .append("<a href=\"").append(escapeHtml(safeUrl))
                  .append("\" style=\"color:#2563eb;text-decoration:none;font-weight:500;\">")
                  .append(escapeHtml(title)).append("</a></li>");
            }
            return sb.length() == 0
                    ? "<li>Explore official documentation and YouTube tutorials for the missing skills.</li>"
                    : sb.toString();
        } catch (Exception e) {
            return "<li>Explore official documentation and YouTube tutorials for the missing skills.</li>";
        }
    }

    private String buildTrainingSearchUrl(String platform, String title, String rawUrl) {
        String p = platform.toLowerCase(Locale.ROOT);
        String encodedTitle = URLEncoder.encode(title, StandardCharsets.UTF_8);

        if (p.contains("youtube")) {
            return "https://www.youtube.com/results?search_query=" + encodedTitle;
        }
        if (p.contains("microsoft") || p.contains("learn")) {
            return "https://learn.microsoft.com/en-us/search/?terms=" + encodedTitle;
        }
        if (p.contains("linkedin")) {
            return "https://www.linkedin.com/learning/search?keywords=" + encodedTitle;
        }
        if (rawUrl.startsWith("https://") && !rawUrl.contains("example.com")) {
            return rawUrl;
        }
        String encodedDocs = URLEncoder.encode(title + " official documentation", StandardCharsets.UTF_8);
        return "https://www.google.com/search?q=" + encodedDocs;
    }

    private String renderCertList(List<String> certs) {
        if (certs.isEmpty()) return "<li>Role-specific industry certification</li>";
        StringBuilder sb = new StringBuilder();
        for (String c : certs) {
            sb.append("<li style=\"margin-bottom:4px;\">").append(escapeHtml(c)).append("</li>");
        }
        return sb.toString();
    }

    /**
     * Sends an interview scheduling notification to the candidate.
     */
    public void notifyInterviewScheduled(
            Application application,
            String jobTitle,
            com.hirestack.entity.Interview interview) {

        users.findById(application.getEmployeeId())
                .ifPresent(user -> {

                    String candidateName = safe(user.getName());
                    String safeJobTitle = safe(jobTitle);

                    String scheduledDateTime =
                            interview.getScheduledAt() == null
                                    ? "To be confirmed"
                                    : interview.getScheduledAt()
                                            .format(DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a"));

                    String mode = safe(interview.getMode());

                    String interviewer =
                            interview.getInterviewerName() == null || interview.getInterviewerName().isBlank()
                                    ? "To be confirmed"
                                    : safe(interview.getInterviewerName());

                    String meetingLink =
                            interview.getLocationOrLink() == null || interview.getLocationOrLink().isBlank()
                                    ? "Not provided"
                                    : safe(interview.getLocationOrLink());

                    String location =
                            interview.getLocation() == null || interview.getLocation().isBlank()
                                    ? "Not provided"
                                    : safe(interview.getLocation());

                    String notes =
                            interview.getNotes() == null || interview.getNotes().isBlank()
                                    ? "No additional instructions were provided."
                                    : safe(interview.getNotes());

                    String subject = "Interview Scheduled - " + safeJobTitle + " | HireStack";

                    String html = """
                            <!DOCTYPE html>
                            <html>
                            <head>
                                <meta charset="UTF-8">
                                <meta name="viewport" content="width=device-width, initial-scale=1.0">
                                <meta name="color-scheme" content="light">
                                <meta name="supported-color-schemes" content="light">
                                <style>
                                    :root { color-scheme: light; }
                                    body { background-color: #f4f6f8 !important; }
                                    .hirestack-header { background-color: #111827 !important; color: #ffffff !important; }
                                    .hirestack-header-subtitle { color: #d1d5db !important; }
                                </style>
                            </head>
                            <body style="margin:0;padding:0;background:#f4f6f8;font-family:Arial,Helvetica,sans-serif;color:#1f2937;">
                            <table width="100%%" cellpadding="0" cellspacing="0" style="background:#f4f6f8;padding:32px 12px;">
                                <tr>
                                    <td align="center">
                                        <table width="620" cellpadding="0" cellspacing="0" style="max-width:620px;width:100%%;background:#ffffff;border-radius:12px;overflow:hidden;border:1px solid #e5e7eb;">
                                            <tr>
                                                <td class="hirestack-header" style="padding:24px 32px;background-color:#111827 !important;color:#ffffff !important;">
                                                    <div style="margin-bottom:8px;">
                                                        <img src="cid:hirestackLogo" alt="HireStack" width="150" style="display:block;width:150px;max-width:150px;height:auto;border:0;">
                                                    </div>
                                                    <div class="hirestack-header-subtitle" style="margin-top:5px;font-size:13px;color:#d1d5db !important;">
                                                        Recruitment Management Platform
                                                    </div>
                                                </td>
                                            </tr>
                                            <tr>
                                                <td style="padding:36px 32px;">
                                                    <p style="margin:0 0 20px;font-size:16px;">Hi %s,</p>
                                                    <h1 style="margin:0 0 16px;font-size:22px;color:#111827;">Interview Scheduled</h1>
                                                    <p style="margin:0 0 24px;line-height:1.7;color:#4b5563;">
                                                        We are pleased to inform you that an interview has been scheduled for your application. Please find the interview details below.
                                                    </p>
                                                    <table width="100%%" cellpadding="0" cellspacing="0" style="background:#f9fafb;border:1px solid #e5e7eb;border-radius:8px;margin-bottom:24px;">
                                                        <tr>
                                                            <td style="padding:14px 16px;font-size:13px;color:#6b7280;width:40%%;">Position</td>
                                                            <td style="padding:14px 16px;font-size:14px;font-weight:600;color:#111827;">%s</td>
                                                        </tr>
                                                        <tr>
                                                            <td style="padding:14px 16px;font-size:13px;color:#6b7280;border-top:1px solid #e5e7eb;">Application ID</td>
                                                            <td style="padding:14px 16px;font-size:14px;font-weight:600;color:#111827;border-top:1px solid #e5e7eb;">#%s</td>
                                                        </tr>
                                                    </table>
                                                    <h2 style="margin:0 0 14px;font-size:17px;color:#111827;">Interview Details</h2>
                                                    <table width="100%%" cellpadding="0" cellspacing="0" style="background:#ffffff;border:1px solid #e5e7eb;border-radius:8px;margin-bottom:28px;">
                                                        <tr>
                                                            <td style="padding:14px 16px;font-size:13px;color:#6b7280;width:40%%;">Date &amp; Time</td>
                                                            <td style="padding:14px 16px;font-size:14px;font-weight:600;color:#111827;">%s</td>
                                                        </tr>
                                                        <tr>
                                                            <td style="padding:14px 16px;font-size:13px;color:#6b7280;border-top:1px solid #e5e7eb;">Interview Type</td>
                                                            <td style="padding:14px 16px;font-size:14px;font-weight:600;color:#111827;border-top:1px solid #e5e7eb;">%s</td>
                                                        </tr>
                                                        <tr>
                                                            <td style="padding:14px 16px;font-size:13px;color:#6b7280;border-top:1px solid #e5e7eb;">Interviewer</td>
                                                            <td style="padding:14px 16px;font-size:14px;font-weight:600;color:#111827;border-top:1px solid #e5e7eb;">%s</td>
                                                        </tr>
                                                        <tr>
                                                            <td style="padding:14px 16px;font-size:13px;color:#6b7280;border-top:1px solid #e5e7eb;">Meeting Link</td>
                                                            <td style="padding:14px 16px;font-size:14px;color:#111827;border-top:1px solid #e5e7eb;word-break:break-word;">%s</td>
                                                        </tr>
                                                        <tr>
                                                            <td style="padding:14px 16px;font-size:13px;color:#6b7280;border-top:1px solid #e5e7eb;">Location</td>
                                                            <td style="padding:14px 16px;font-size:14px;color:#111827;border-top:1px solid #e5e7eb;">%s</td>
                                                        </tr>
                                                        <tr>
                                                            <td style="padding:14px 16px;font-size:13px;color:#6b7280;border-top:1px solid #e5e7eb;vertical-align:top;">Notes</td>
                                                            <td style="padding:14px 16px;font-size:14px;line-height:1.6;color:#111827;border-top:1px solid #e5e7eb;">%s</td>
                                                        </tr>
                                                    </table>
                                                    <p style="margin:0;line-height:1.7;color:#4b5563;">
                                                        Please make sure you are available at the scheduled time and review the interview details before the interview.
                                                    </p>
                                                </td>
                                            </tr>
                                            %s
                                        </table>
                                    </td>
                                </tr>
                            </table>
                            </body>
                            </html>
                            """
                            .formatted(
                                    candidateName,
                                    safeJobTitle,
                                    application.getId(),
                                    scheduledDateTime,
                                    mode,
                                    interviewer,
                                    meetingLink,
                                    location,
                                    notes,
                                    EmailFooter.MARKER
                            );

                    send("INTERVIEW_SCHEDULED", user.getEmail(), subject, html);
                });
    }

    /**
     * Generic email sender.
     */
    public void send(
            String templateCode,
            String to,
            String subject,
            String html) {

        try {

            MimeMessage message = mailSender.createMimeMessage();

            MimeMessageHelper helper = new MimeMessageHelper(
                    message,
                    true,
                    "UTF-8");

            helper.setFrom(fromAddress, fromName);
            helper.setTo(to);
            helper.setSubject(subject);
            if (html == null || html.indexOf(EmailFooter.MARKER) < 0
                    || html.indexOf(EmailFooter.MARKER) != html.lastIndexOf(EmailFooter.MARKER)) {
                throw new IllegalArgumentException("Email body must contain exactly one shared footer marker");
            }

            String htmlWithFooter = html.replace(EmailFooter.MARKER, EmailFooter.html());
            helper.setText(buildPlainText(html), htmlWithFooter);

            if (htmlWithFooter.contains("cid:hirestackLogo")) {
                ClassPathResource logo = new ClassPathResource("static/logo.png");
                if (logo.exists()) {
                    helper.addInline("hirestackLogo", logo);
                }
            }

            mailSender.send(message);

        } catch (Exception e) {
            System.err.println("Email send failed [" + templateCode + "] to " + to + ": " + e.getMessage());
            e.printStackTrace();
            throw new RuntimeException(
                    "Unable to send email: " + templateCode,
                    e);
        }
    }

    private String buildPlainText(String html) {
        int footerStart = html.indexOf(EmailFooter.MARKER);
        String text = html.substring(0, footerStart)
                .replaceAll("(?is)<head\\b[^>]*>.*?</head>", " ")
                .replaceAll("(?is)<style\\b[^>]*>.*?</style>", " ")
                .replaceAll("(?i)<br\\s*/?>", "\n")
                .replaceAll("(?i)</(p|div|h[1-6]|tr|li)>", "\n")
                .replaceAll("(?i)</td>", " | ")
                .replaceAll("(?s)<[^>]+>", "")
                .replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#039;", "'")
                .replace("&#39;", "'")
                .replaceAll("[\\t\\x0B\\f\\r ]+", " ")
                .replaceAll(" *\\n *", "\n")
                .replaceAll("\\n{3,}", "\n\n")
                .strip();

        return text + "\n\n" + EmailFooter.plainText();
    }

    /**
     * Sends a password reset email to the user.
     */
    public void sendPasswordReset(
            User user,
            String rawToken) {

        String candidateName = safe(user.getName());
        String resetUrl = baseUrl + "/reset-password.html?token=" + rawToken;
        String subject = "Reset your HireStack password";

        String html = """
                <!DOCTYPE html>
                <html>
                <head>
                    <meta charset="UTF-8">
                    <meta name="viewport" content="width=device-width, initial-scale=1.0">
                    <meta name="color-scheme" content="light">
                    <meta name="supported-color-schemes" content="light">
                    <style>
                        :root { color-scheme: light; }
                        body { background-color: #f4f6f8 !important; }
                        .hirestack-header { background-color: #111827 !important; color: #ffffff !important; }
                        .hirestack-header-subtitle { color: #d1d5db !important; }
                        .reset-button {
                            display: inline-block;
                            padding: 12px 22px;
                            background-color: #111827;
                            color: #ffffff !important;
                            text-decoration: none;
                            border-radius: 6px;
                            font-size: 14px;
                            font-weight: 600;
                        }
                    </style>
                </head>
                <body style="margin:0;padding:0;background:#f4f6f8;font-family:Arial,Helvetica,sans-serif;color:#1f2937;">
                    <table width="100%%" cellpadding="0" cellspacing="0" border="0" style="background:#f4f6f8;padding:32px 12px;">
                        <tr>
                            <td align="center">
                                <table width="620" cellpadding="0" cellspacing="0" border="0" style="max-width:620px;width:100%%;background:#ffffff;border-radius:12px;overflow:hidden;border:1px solid #e5e7eb;">
                                    <tr>
                                        <td class="hirestack-header" style="padding:24px 32px;background-color:#111827 !important;color:#ffffff !important;">
                                            <div style="margin-bottom:8px;">
                                                <img src="cid:hirestackLogo" alt="HireStack" width="150" style="display:block;width:150px;max-width:150px;height:auto;border:0;">
                                            </div>
                                            <div class="hirestack-header-subtitle" style="margin-top:5px;font-size:13px;color:#d1d5db !important;">
                                                Recruitment Management Platform
                                            </div>
                                        </td>
                                    </tr>
                                    <tr>
                                        <td style="padding:36px 32px;">
                                            <p style="margin:0 0 20px;font-size:16px;">Hi %s,</p>
                                            <h1 style="margin:0 0 16px;font-size:22px;color:#111827;">Reset your password</h1>
                                            <p style="margin:0 0 24px;line-height:1.7;color:#4b5563;">
                                                We received a request to reset the password for your HireStack account. Click the button below to create a new password.
                                            </p>
                                            <div style="margin:0 0 24px;">
                                                <a href="%s" class="reset-button" style="display:inline-block;padding:12px 22px;background-color:#111827;color:#ffffff !important;text-decoration:none;border-radius:6px;font-size:14px;font-weight:600;">
                                                    Reset Password
                                                </a>
                                            </div>
                                            <p style="margin:0 0 16px;line-height:1.7;color:#6b7280;font-size:13px;">
                                                This password reset link will expire in 15 minutes and can only be used once.
                                            </p>
                                            <p style="margin:0;line-height:1.7;color:#6b7280;font-size:13px;">
                                                If you did not request a password reset, you can safely ignore this email. Your current password will remain unchanged.
                                            </p>
                                        </td>
                                    </tr>
                                    %s
                                </table>
                            </td>
                        </tr>
                    </table>
                </body>
                </html>
                """.formatted(candidateName, resetUrl, EmailFooter.MARKER);

        send("PASSWORD_RESET", user.getEmail(), subject, html);
    }

    private String buildApplicationSubject(
            String jobTitle,
            String status) {

        return switch (status) {
            case "SHORTLISTED" -> "Your application has been shortlisted - " + jobTitle + " | HireStack";
            case "UNDER_REVIEW" -> "Application update - " + jobTitle + " | HireStack";
            case "INTERVIEW" -> "Interview update - " + jobTitle + " | HireStack";
            case "SELECTED" -> "Congratulations! Application update - " + jobTitle + " | HireStack";
            case "REJECTED" -> "Application update - " + jobTitle + " | HireStack";
            case "WITHDRAWN" -> "Application withdrawn - " + jobTitle + " | HireStack";
            default -> "Application update - " + jobTitle + " | HireStack";
        };
    }

    private String buildApplicationEmail(
            String candidateName,
            String jobTitle,
            Application application,
            String status) {

        String statusTitle = formatStatus(status);
        String statusMessage = statusMessage(status);

        return """
                <!DOCTYPE html>
                <html>
                <head>
                    <meta charset="UTF-8">
                    <meta name="viewport" content="width=device-width, initial-scale=1.0">
                    <meta name="color-scheme" content="light">
                    <meta name="supported-color-schemes" content="light">
                    <style>
                        :root { color-scheme: light; }
                        html { color-scheme: light; background-color: #f4f6f8; }
                        body { background-color: #f4f6f8 !important; color: #1f2937 !important; }
                        .hirestack-header { background-color: #111827 !important; color: #ffffff !important; }
                        .hirestack-header-text { color: #ffffff !important; }
                        .hirestack-header-subtitle { color: #d1d5db !important; }
                    </style>
                </head>
                <body style="margin:0;padding:0;background:#f4f6f8;font-family:Arial,Helvetica,sans-serif;color:#1f2937;">
                <table width="100%%" cellpadding="0" cellspacing="0" border="0" style="background:#f4f6f8;padding:32px 12px;">
                    <tr>
                        <td align="center">
                            <table width="620" cellpadding="0" cellspacing="0" border="0" style="max-width:620px;width:100%%;background:#ffffff;border-radius:12px;overflow:hidden;border:1px solid #e5e7eb;">
                                <tr>
                                    <td class="hirestack-header" bgcolor="#111827" style="padding:24px 32px;background-color:#111827 !important;color:#ffffff !important;">
                                        <div style="margin-bottom:8px;">
                                            <img src="cid:hirestackLogo" alt="HireStack" width="150" style="display:block;width:150px;max-width:150px;height:auto;border:0;">
                                        </div>
                                        <div class="hirestack-header-subtitle" style="margin-top:5px;font-size:13px;color:#d1d5db !important;">
                                            Recruitment Management Platform
                                        </div>
                                    </td>
                                </tr>
                                <tr>
                                    <td style="padding:36px 32px;">
                                        <p style="margin:0 0 20px;font-size:16px;">Hi %s,</p>
                                        <h1 style="margin:0 0 16px;font-size:22px;color:#111827;">Application update</h1>
                                        <p style="margin:0 0 24px;line-height:1.7;color:#4b5563;">%s</p>
                                        <table width="100%%" cellpadding="0" cellspacing="0" border="0" style="background:#f9fafb;border:1px solid #e5e7eb;border-radius:8px;margin-bottom:28px;">
                                            <tr>
                                                <td style="padding:14px 16px;font-size:13px;color:#6b7280;width:40%%;">Position</td>
                                                <td style="padding:14px 16px;font-size:14px;font-weight:600;color:#111827;">%s</td>
                                            </tr>
                                            <tr>
                                                <td style="padding:14px 16px;font-size:13px;color:#6b7280;border-top:1px solid #e5e7eb;">Application ID</td>
                                                <td style="padding:14px 16px;font-size:14px;font-weight:600;color:#111827;border-top:1px solid #e5e7eb;">#%s</td>
                                            </tr>
                                            <tr>
                                                <td style="padding:14px 16px;font-size:13px;color:#6b7280;border-top:1px solid #e5e7eb;">Current status</td>
                                                <td style="padding:14px 16px;border-top:1px solid #e5e7eb;">
                                                    <span style="display:inline-block;padding:6px 12px;border-radius:20px;background:#eef2ff;color:#3730a3;font-size:12px;font-weight:700;">%s</span>
                                                </td>
                                            </tr>
                                        </table>
                                        <p style="margin:0;line-height:1.7;color:#4b5563;">%s</p>
                                    </td>
                                </tr>
                                %s
                            </table>
                        </td>
                    </tr>
                </table>
                </body>
                </html>
                """
                .formatted(
                        candidateName,
                        statusMessage,
                        jobTitle,
                        application.getId(),
                        statusTitle,
                        closingMessage(status),
                        EmailFooter.MARKER);
    }

    private String statusMessage(String status) {
        return switch (status) {
            case "SHORTLISTED" ->
                "We are pleased to inform you that your application has been shortlisted for the next stage of our recruitment process.";
            case "UNDER_REVIEW" ->
                "Your application is currently under review by our recruitment team. We will contact you if your application progresses to the next stage.";
            case "INTERVIEW" ->
                "Your application has progressed to the interview stage. Interview details will be shared with you separately.";
            case "SELECTED" ->
                "Congratulations. We are pleased to inform you that your application has been selected. Our recruitment team will contact you with the next steps.";
            case "REJECTED" ->
                "After reviewing your application, we will not be progressing your application to the next stage at this time.";
            case "WITHDRAWN" ->
                "Your application has been successfully withdrawn from the recruitment process.";
            default ->
                "Your application status has been updated by our recruitment team.";
        };
    }

    private String closingMessage(String status) {
        return switch (status) {
            case "SHORTLISTED" ->
                "Please keep an eye on your registered email address for further communication regarding the next stage.";
            case "UNDER_REVIEW" ->
                "We appreciate your interest in HireStack and will contact you if there is a further update.";
            case "INTERVIEW" ->
                "Please monitor your email for the interview schedule and meeting details.";
            case "SELECTED" ->
                "We look forward to continuing the recruitment process with you.";
            case "REJECTED" ->
                "We appreciate your interest in HireStack and encourage you to consider future opportunities that match your experience.";
            case "WITHDRAWN" ->
                "Thank you for your interest in the opportunity.";
            default ->
                "Please monitor your registered email address for future updates.";
        };
    }

    private String formatStatus(String status) {
        if (status == null || status.isBlank()) {
            return "Updated";
        }
        String formatted = status.replace("_", " ").toLowerCase();
        return Character.toUpperCase(formatted.charAt(0)) + formatted.substring(1);
    }

    private String safe(String value) {
        if (value == null || value.isBlank()) {
            return "Candidate";
        }
        return escapeHtml(value);
    }

    private String escapeHtml(String value) {
        return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
