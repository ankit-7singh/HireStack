package com.hirestack.dto;

import com.hirestack.entity.EmployeeProfile;
import com.hirestack.entity.User;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record CandidateProfileResponse(
        Long userId,
        String name,
        String email,
        String country,
        String countryCode,
        String phoneNumber,
        String status,
        String headline,
        BigDecimal totalExperienceYears,
        String currentOrganisation,
        String currentDesignation,
        BigDecimal currentCtc,
        String previousOrganisations,
        String skillsJson,
        String educationJson,
        String certificationsJson,
        String preferredLocation,
        BigDecimal expectedSalary,
        Integer noticePeriodDays,
        LocalDateTime updatedAt
) {
    public static CandidateProfileResponse of(User user, EmployeeProfile profile) {
        return new CandidateProfileResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getCountry(),
                user.getCountryCode(),
                user.getPhoneNumber(),
                user.getStatus(),
                profile != null ? profile.getHeadline() : null,
                profile != null ? profile.getTotalExperienceYears() : null,
                profile != null ? profile.getCurrentOrganisation() : null,
                profile != null ? profile.getCurrentDesignation() : null,
                profile != null ? profile.getCurrentCtc() : null,
                profile != null ? profile.getPreviousOrganisations() : "[]",
                profile != null ? profile.getSkillsJson() : "[]",
                profile != null ? profile.getEducationJson() : "[]",
                profile != null ? profile.getCertificationsJson() : "[]",
                profile != null ? profile.getPreferredLocation() : null,
                profile != null ? profile.getExpectedSalary() : null,
                profile != null ? profile.getNoticePeriodDays() : null,
                profile != null ? profile.getUpdatedAt() : null
        );
    }
}