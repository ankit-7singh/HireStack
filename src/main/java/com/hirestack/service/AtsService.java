package com.hirestack.service;

import com.hirestack.entity.Cv;
import com.hirestack.entity.EmployeeProfile;
import com.hirestack.entity.JobPosting;
import com.hirestack.repository.EmployeeProfileRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.regex.Pattern;

@Service
public class AtsService {
    @Value("${app.ats.default-threshold:60}")
    private double threshold;

    private final EmployeeProfileRepository profiles;

    public AtsService(EmployeeProfileRepository profiles) {
        this.profiles = profiles;
    }

    public Result score(Cv cv, JobPosting job) {
        String candidateText = buildCandidateText(cv);
        String jobText = norm((job.getDescription() == null ? "" : job.getDescription()) + " "
                + (job.getRequiredSkillsJson() == null ? "" : job.getRequiredSkillsJson()) + " "
                + (job.getPreferredSkillsJson() == null ? "" : job.getPreferredSkillsJson()));

        double similarity = cosine(tfidf(candidateText), tfidf(jobText));
        List<String> required = skills(job.getRequiredSkillsJson());
        List<String> preferred = skills(job.getPreferredSkillsJson());
        List<String> matched = new ArrayList<>();
        List<String> missing = new ArrayList<>();

        for (String skill : required) {
            if (containsSkill(candidateText, skill)) matched.add(skill);
            else missing.add(skill);
        }

        double skillRatio = required.isEmpty() ? 1.0 : matched.size() / (double) required.size();
        double experienceFactor = experienceFit(cv.getEmployeeId(), job);
        double score = Math.min(100.0,
                (0.55 * skillRatio + 0.25 * similarity + 0.20 * experienceFactor) * 100.0);

        for (String skill : preferred) {
            if (containsSkill(candidateText, skill) && !matched.contains(skill)) matched.add(skill);
        }

        BigDecimal rounded = BigDecimal.valueOf(score).setScale(2, RoundingMode.HALF_UP);
        return new Result(rounded, matched, missing, score >= threshold);
    }

    private String buildCandidateText(Cv cv) {
        StringBuilder text = new StringBuilder(cv.getExtractedText() == null ? "" : cv.getExtractedText());
        profiles.findById(cv.getEmployeeId()).ifPresent(p -> {
            append(text, p.getHeadline());
            append(text, p.getCurrentOrganisation());
            append(text, p.getCurrentDesignation());
            append(text, p.getPreviousOrganisations());
            append(text, p.getSkillsJson());
            append(text, p.getEducationJson());
            append(text, p.getCertificationsJson());
        });
        return norm(text.toString());
    }

    private void append(StringBuilder target, String value) {
        if (value != null && !value.isBlank()) target.append(' ').append(value);
    }

    private double experienceFit(Long employeeId, JobPosting job) {
        if (job.getMinExperienceYears() == null && job.getMaxExperienceYears() == null) return 1.0;
        return profiles.findById(employeeId).map(p -> {
            double exp = p.getTotalExperienceYears() == null ? 0 : p.getTotalExperienceYears().doubleValue();
            double min = job.getMinExperienceYears() == null ? 0 : job.getMinExperienceYears().doubleValue();
            double max = job.getMaxExperienceYears() == null ? Double.POSITIVE_INFINITY : job.getMaxExperienceYears().doubleValue();
            if (exp >= min && exp <= max) return 1.0;
            if (exp < min && min > 0) return Math.max(0, exp / min);
            if (Double.isFinite(max) && exp > max) return Math.max(0, max / exp);
            return 1.0;
        }).orElse(0.0);
    }

    private boolean containsSkill(String text, String skill) {
        String n = norm(skill);
        if (n.isBlank()) return false;
        return Pattern.compile("(?<![a-z0-9+#])" + Pattern.quote(n) + "(?![a-z0-9+#])")
                .matcher(text).find();
    }

    private String norm(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9+#. ]", " ")
                .replaceAll("\\s+", " ").trim();
    }

    private List<String> skills(String json) {
        if (json == null || json.isBlank()) return List.of();
        String x = json.replaceAll("[\\[\\]\"]", "");
        return Arrays.stream(x.split(","))
                .map(String::trim).filter(s -> !s.isBlank()).toList();
    }

    private Map<String, Double> tfidf(String text) {
        List<String> tokens = Arrays.stream(text.split("\\s+"))
                .filter(s -> s.length() > 1).toList();
        Map<String, Integer> counts = new HashMap<>();
        for (String token : tokens) counts.merge(token, 1, Integer::sum);
        Map<String, Double> vector = new HashMap<>();
        int n = Math.max(1, tokens.size());
        counts.forEach((token, count) -> vector.put(token,
                (1 + Math.log(count)) * Math.log(1.0 + n / (1.0 + count))));
        return vector;
    }

    private double cosine(Map<String, Double> a, Map<String, Double> b) {
        Set<String> keys = new HashSet<>(a.keySet());
        keys.retainAll(b.keySet());
        double dot = 0, na = 0, nb = 0;
        for (double x : a.values()) na += x * x;
        for (double x : b.values()) nb += x * x;
        for (String key : keys) dot += a.get(key) * b.get(key);
        return na == 0 || nb == 0 ? 0 : dot / (Math.sqrt(na) * Math.sqrt(nb));
    }

    public record Result(BigDecimal score, List<String> matched, List<String> missing, boolean qualifies) {}
}
