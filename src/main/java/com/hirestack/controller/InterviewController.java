package com.hirestack.controller;

import com.hirestack.dto.InterviewRequest;
import com.hirestack.entity.Interview;
import com.hirestack.security.CurrentUserProvider;
import com.hirestack.service.ApplicationService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/interviews")
public class InterviewController {

    private final ApplicationService applications;
    private final CurrentUserProvider current;

    public InterviewController(
            ApplicationService applications,
            CurrentUserProvider current) {
        this.applications = applications;
        this.current = current;
    }

    @PostMapping
    public Interview schedule(
            Authentication authentication,
            @Valid @RequestBody InterviewRequest request) {

        Long recruiterId =
                current.require(authentication).getId();

        return applications.schedule(
                request.applicationId(),
                recruiterId,
                request.scheduledAt(),
                request.mode(),
                request.interviewerName(),
                request.meetingLink(),
                request.location(),
                request.notes()
        );
    }
}