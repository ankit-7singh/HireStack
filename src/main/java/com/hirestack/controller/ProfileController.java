//ProfileController.java
package com.hirestack.controller;

import com.hirestack.dto.CandidateProfileResponse;
import com.hirestack.entity.EmployeeProfile;
import com.hirestack.entity.User;
import com.hirestack.repository.EmployeeProfileRepository;
import com.hirestack.repository.UserRepository;
import com.hirestack.security.CurrentUserProvider;
import com.hirestack.service.EmployeeProfileService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api/profile")
public class ProfileController {

    private final EmployeeProfileService service;
    private final EmployeeProfileRepository profileRepository;
    private final UserRepository userRepository;
    private final CurrentUserProvider current;

    public ProfileController(
            EmployeeProfileService service,
            EmployeeProfileRepository profileRepository,
            UserRepository userRepository,
            CurrentUserProvider current) {
        this.service = service;
        this.profileRepository = profileRepository;
        this.userRepository = userRepository;
        this.current = current;
    }

    @GetMapping
    @PreAuthorize("hasRole('EMPLOYEE')")
    public Object get(Authentication authentication) {
        User user = current.require(authentication);
        return CandidateProfileResponse.of(user, service.get(user.getId()));
    }

    @PutMapping
    @PreAuthorize("hasRole('EMPLOYEE')")
    public Object save(
            Authentication authentication,
            @Valid @RequestBody Request request) {

        Long userId = current.require(authentication).getId();

        Object saved = service.save(
                userId,
                request.headline(),
                request.totalExperienceYears(),
                request.currentOrganisation(),
                request.currentDesignation(),
                request.previousOrganisations(),
                request.skillsJson(),
                request.educationJson(),
                request.certificationsJson(),
                request.preferredLocation(),
                request.expectedSalary(),
                request.noticePeriodDays()
        );

        // Save currentCtc cleanly even without changing EmployeeProfileService signature
        if (saved instanceof EmployeeProfile profile) {
            profile.setCurrentCtc(request.currentCtc());
            return profileRepository.save(profile);
        }

        return profileRepository.findById(userId)
                .map(p -> {
                    p.setCurrentCtc(request.currentCtc());
                    return profileRepository.save(p);
                })
                .orElse(null);
    }

    @GetMapping("/candidates/{userId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECRUITER')")
    public CandidateProfileResponse getCandidateProfile(@PathVariable Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + userId));
        EmployeeProfile profile = profileRepository.findById(userId).orElse(null);
        return CandidateProfileResponse.of(user, profile);
    }

    public record Request(
            @NotBlank(message = "Professional headline is required")
            @Size(max = 255, message = "Professional headline is too long")
            String headline,
            @NotNull(message = "Total experience is required")
            @DecimalMin(value = "0.0", message = "Experience cannot be negative")
            BigDecimal totalExperienceYears,
            @NotBlank(message = "Current organisation is required")
            @Size(max = 180, message = "Current organisation is too long")
            String currentOrganisation,
            @NotBlank(message = "Current designation is required")
            @Size(max = 180, message = "Current designation is too long")
            String currentDesignation,
            @DecimalMin(value = "0.0", message = "Current CTC cannot be negative")
            BigDecimal currentCtc,
            String previousOrganisations,
            @NotBlank(message = "At least one skill is required")
            String skillsJson,
            @NotBlank(message = "At least one education entry is required")
            String educationJson,
            String certificationsJson,
            @Size(max = 180, message = "Preferred location is too long")
            String preferredLocation,
            @DecimalMin(value = "0.0", message = "Expected salary cannot be negative")
            BigDecimal expectedSalary,
            @Min(value = 0, message = "Notice period cannot be negative")
            Integer noticePeriodDays
    ) {
    }
}
