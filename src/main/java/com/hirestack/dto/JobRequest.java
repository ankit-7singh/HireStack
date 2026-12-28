package com.hirestack.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;

public record JobRequest(@NotBlank String title, @NotBlank String description, String department, String location,
        String employmentType, String requiredSkillsJson, String preferredSkillsJson, BigDecimal minExperienceYears,
        BigDecimal maxExperienceYears, BigDecimal salaryMin, BigDecimal salaryMax, LocalDate deadline, String status) {
}
