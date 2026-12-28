package com.hirestack.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hirestack.entity.JobPosting;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.*;

@Service
public class AiUpskillingService {

    private final RestClient restClient = RestClient.create();
    private final ObjectMapper mapper = new ObjectMapper();

    @Value("${ai.gemini.api-key:}")
    private String apiKey;

    @Value("${ai.gemini.model:gemini-2.5-flash}")
    private String model;

    public record TrainingResource(String skill, String platform, String title, String url) {}

    public record GeneratedPlan(
            String feedback,
            String roadmapText,
            List<TrainingResource> youtubeLinks,
            List<String> certifications
    ) {}

    public GeneratedPlan generatePlan(
            JobPosting job,
            double atsScore,
            double passThreshold,
            List<String> missingSkills,
            int rejectionCount,
            int cooldownDays) {

        String jobTitle = job != null && job.getTitle() != null && !job.getTitle().isBlank()
                ? job.getTitle().trim()
                : "Target Role";
        String jobDescription = job != null && job.getDescription() != null ? job.getDescription().trim() : "";
        String requiredSkills = job != null && job.getRequiredSkillsJson() != null ? job.getRequiredSkillsJson() : "[]";

        List<String> prioritySkills = (missingSkills == null || missingSkills.isEmpty())
                ? List.of(jobTitle)
                : missingSkills.stream().filter(s -> s != null && !s.isBlank()).distinct().limit(5).toList();

        List<TrainingResource> baselineLinks = buildDynamicBaselineResources(jobTitle, prioritySkills);

        if (apiKey == null || apiKey.isBlank()) {
            return buildFallback(jobTitle, atsScore, passThreshold, prioritySkills, rejectionCount, cooldownDays, baselineLinks);
        }

        String duration = rejectionCount >= 3 ? "3 to 6 months" : "4 to 6 weeks";
        String prompt = """
                You are an AI Career Coach inside an Applicant Tracking System (HireStack).
                A candidate was rejected for the following role:
                - Job Title: %s
                - Role Description: %s
                - Required Skills: %s
                - Candidate ATS Score: %.2f%% (Pass threshold: %.0f%%)
                - Missing Skills: %s
                - Total Rejections: %d
                - Cooldown Period: %d days

                Generate a personalized upskilling plan tailored SPECIFICALLY to this job domain and missing skills (works for any field: AI Agents, Machine Learning, Cloud, Security, Software, Data, Management, etc.).
                Return ONLY a valid JSON object matching this exact structure:
                {
                  "feedback": "Exactly 2 concise, constructive sentences explaining the skill gap for this specific role.",
                  "roadmap": "A structured %s learning roadmap with clear milestones separated by newlines.",
                  "trainingResources": [
                    {
                      "skill": "Name of missing skill or topic",
                      "platform": "YouTube / Official Docs / Coursera / DeepLearning.AI / LinkedIn Learning / GitHub / etc.",
                      "title": "Specific course, documentation, or playlist name",
                      "url": "Official root/portal HTTPS URL (e.g. https://www.deeplearning.ai/ or https://learn.microsoft.com/) or leave empty if unsure"
                    }
                  ],
                  "certifications": [
                    "Real, industry-recognized certification 1 for this exact role",
                    "Real, industry-recognized certification 2 for this exact role",
                    "Real, industry-recognized certification 3 for this exact role"
                  ]
                }
                Rules:
                - Include 4 to 6 trainingResources mixing YouTube/social learning and official vendor documentation or course platforms.
                - Only include real, well-known official HTTPS URLs; never invent deep links that might 404.
                - Recommend certifications strictly relevant to "%s" and the missing skills.
                """.formatted(
                jobTitle,
                jobDescription.length() > 500 ? jobDescription.substring(0, 500) : jobDescription,
                requiredSkills,
                atsScore,
                passThreshold,
                prioritySkills,
                rejectionCount,
                cooldownDays,
                duration,
                jobTitle
        );

        try {
            String url = "https://generativelanguage.googleapis.com/v1beta/models/"
                    + model + ":generateContent?key=" + apiKey.trim();

            Map<String, Object> body = Map.of(
                    "contents", List.of(Map.of(
                            "parts", List.of(Map.of("text", prompt))
                    )),
                    "generationConfig", Map.of(
                            "responseMimeType", "application/json",
                            "temperature", 0.4
                    )
            );

            String response = restClient.post()
                    .uri(url)
                    .header("Content-Type", "application/json")
                    .body(body)
                    .retrieve()
                    .body(String.class);

            JsonNode root = mapper.readTree(response);
            String rawText = root.path("candidates").get(0)
                    .path("content").path("parts").get(0)
                    .path("text").asText("").trim();

            String cleaned = rawText
                    .replaceAll("^```json\\s*", "")
                    .replaceAll("^```\\s*", "")
                    .replaceAll("\\s*```$", "")
                    .trim();

            JsonNode parsed = mapper.readTree(cleaned);
            String feedback = parsed.path("feedback").asText("").trim();
            String roadmap = parsed.path("roadmap").asText("").trim();

            List<TrainingResource> resources = new ArrayList<>();
            if (parsed.path("trainingResources").isArray()) {
                for (JsonNode n : parsed.path("trainingResources")) {
                    String skill = n.path("skill").asText(jobTitle).trim();
                    String platform = n.path("platform").asText("Training").trim();
                    String title = n.path("title").asText(skill + " Training").trim();
                    String resUrl = sanitizeOrBuildSearchUrl(n.path("url").asText("").trim(), platform, skill + " " + title);
                    resources.add(new TrainingResource(skill, platform, title, resUrl));
                }
            }

            List<String> certs = new ArrayList<>();
            if (parsed.path("certifications").isArray()) {
                for (JsonNode n : parsed.path("certifications")) {
                    String c = n.asText("").trim();
                    if (!c.isBlank()) {
                        certs.add(c);
                    }
                }
            }

            if (feedback.isBlank() || roadmap.isBlank()) {
                return buildFallback(jobTitle, atsScore, passThreshold, prioritySkills, rejectionCount, cooldownDays, baselineLinks);
            }
            if (resources.isEmpty()) {
                resources = baselineLinks;
            }
            if (certs.isEmpty()) {
                certs = dynamicFallbackCertifications(jobTitle, prioritySkills);
            }

            return new GeneratedPlan(feedback, roadmap, resources, certs);
        } catch (Exception e) {
            return buildFallback(jobTitle, atsScore, passThreshold, prioritySkills, rejectionCount, cooldownDays, baselineLinks);
        }
    }

    private String sanitizeOrBuildSearchUrl(String url, String platform, String query) {
        if (url != null && (url.startsWith("https://") || url.startsWith("http://"))) {
            return url;
        }
        String encoded = URLEncoder.encode(query, StandardCharsets.UTF_8);
        String p = platform == null ? "" : platform.toLowerCase(Locale.ROOT);
        if (p.contains("youtube")) {
            return "[https://www.youtube.com/results?search_query=](https://www.youtube.com/results?search_query=)" + encoded;
        }
        if (p.contains("coursera")) {
            return "[https://www.coursera.org/search?query=](https://www.coursera.org/search?query=)" + encoded;
        }
        if (p.contains("linkedin")) {
            return "[https://www.linkedin.com/learning/search?keywords=](https://www.linkedin.com/learning/search?keywords=)" + encoded;
        }
        if (p.contains("github")) {
            return "[https://github.com/search?q=](https://github.com/search?q=)" + encoded;
        }
        return "[https://www.google.com/search?q=](https://www.google.com/search?q=)" + encoded + "+official+documentation+course";
    }

    private List<TrainingResource> buildDynamicBaselineResources(String jobTitle, List<String> skills) {
        List<TrainingResource> list = new ArrayList<>();
        for (String skill : skills) {
            String encodedSkill = URLEncoder.encode(skill + " full course tutorial", StandardCharsets.UTF_8);
            list.add(new TrainingResource(
                    skill,
                    "YouTube",
                    skill + " Full Course & Hands-on Tutorial",
                    "[https://www.youtube.com/results?search_query=](https://www.youtube.com/results?search_query=)" + encodedSkill
            ));
            String encodedCourse = URLEncoder.encode(skill + " " + jobTitle, StandardCharsets.UTF_8);
            list.add(new TrainingResource(
                    skill,
                    "Coursera / Official",
                    skill + " Structured Course & Official Learning Path",
                    "[https://www.coursera.org/search?query=](https://www.coursera.org/search?query=)" + encodedCourse
            ));
        }
        return list.stream().limit(6).toList();
    }

    private GeneratedPlan buildFallback(
            String jobTitle,
            double atsScore,
            double passThreshold,
            List<String> skills,
            int rejectionCount,
            int cooldownDays,
            List<TrainingResource> resources) {

        String skillList = String.join(", ", skills);
        String feedback = String.format(
                "Your profile scored %.2f%% for %s against the %.0f%% screening benchmark, primarily due to gaps in %s. " +
                        "Use the %d-day cooldown window to complete hands-on training and portfolio projects in these areas before re-applying.",
                atsScore, jobTitle, passThreshold, skillList, cooldownDays
        );

        String roadmap = rejectionCount >= 3
                ? "Month 1: Master core concepts and official documentation for " + skillList + "\n" +
                  "Month 2: Build and publish 2 practical portfolio projects relevant to " + jobTitle + "\n" +
                  "Month 3+: Earn a recognized certification, update your CV with measurable outcomes, and practice interviews"
                : "Weeks 1-2: Complete focused tutorials and official guides covering " + skillList + "\n" +
                  "Weeks 3-4: Build a hands-on mini-project for " + jobTitle + " and update your CV";

        return new GeneratedPlan(feedback, roadmap, resources, dynamicFallbackCertifications(jobTitle, skills));
    }

    private List<String> dynamicFallbackCertifications(String jobTitle, List<String> skills) {
        String primary = skills.isEmpty() ? jobTitle : skills.get(0);
        return List.of(
                "Official Vendor / Professional Certification in " + primary,
                jobTitle + " Specialization Certificate (Coursera / edX / LinkedIn Learning)"
        );
    }
}