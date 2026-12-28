package com.hirestack.service;

import com.hirestack.entity.EmployeeProfile;
import com.hirestack.repository.EmployeeProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class EmployeeProfileService {

    private final EmployeeProfileRepository repo;

    public EmployeeProfileService(EmployeeProfileRepository repo) {
        this.repo = repo;
    }

    public EmployeeProfile get(Long userId) {
        return repo.findById(userId)
                .orElseGet(() -> {
                    EmployeeProfile profile = new EmployeeProfile();
                    profile.setUserId(userId);
                    return profile;
                });
    }

    @Transactional
    public EmployeeProfile save(
            Long userId,
            String headline,
            BigDecimal totalExperienceYears,
            String currentOrganisation,
            String currentDesignation,
            String previousOrganisations,
            String skillsJson,
            String educationJson,
            String certificationsJson,
            String preferredLocation,
            BigDecimal expectedSalary,
            Integer noticePeriodDays) {

        EmployeeProfile profile = repo.findById(userId)
                .orElseGet(() -> {
                    EmployeeProfile p = new EmployeeProfile();
                    p.setUserId(userId);
                    return p;
                });

        profile.setUserId(userId);

        profile.setHeadline(
                normalizeText(headline)
        );

        profile.setTotalExperienceYears(
                totalExperienceYears
        );

        profile.setCurrentOrganisation(
                normalizeText(currentOrganisation)
        );

        profile.setCurrentDesignation(
                normalizeText(currentDesignation)
        );

        profile.setPreviousOrganisations(
                normalizeJson(previousOrganisations)
        );

        profile.setSkillsJson(
                normalizeJson(skillsJson)
        );

        profile.setEducationJson(
                normalizeJson(educationJson)
        );

        profile.setCertificationsJson(
                normalizeJson(certificationsJson)
        );

        profile.setPreferredLocation(
                normalizeText(preferredLocation)
        );

        profile.setExpectedSalary(
                expectedSalary
        );

        profile.setNoticePeriodDays(
                noticePeriodDays
        );

        return repo.save(profile);
    }

    private String normalizeJson(String value) {
        return value == null || value.isBlank()
                ? "[]"
                : value;
    }

    private String normalizeText(String value) {
        return value == null || value.isBlank()
                ? null
                : value.trim();
    }
}