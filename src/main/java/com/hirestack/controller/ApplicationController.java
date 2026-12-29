// ApplicationController.java
package com.hirestack.controller;

import com.hirestack.dto.ApplicationRequest;
import com.hirestack.dto.ApplicationEligibilityView;
import com.hirestack.dto.ApplicationHistoryView;
import com.hirestack.dto.ApplicationView;
import com.hirestack.dto.CvDownload;
import com.hirestack.dto.StatusRequest;
import com.hirestack.entity.Application;
import com.hirestack.repository.ApplicationRepository;
import com.hirestack.security.CurrentUserProvider;
import com.hirestack.service.ApplicationService;
import com.hirestack.service.CvStorageService;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/applications")
public class ApplicationController {

    private final ApplicationService service;
    private final CurrentUserProvider current;
    private final ApplicationRepository apps;
    private final CvStorageService cvs;

    public ApplicationController(
            ApplicationService service,
            CurrentUserProvider current,
            ApplicationRepository apps,
            CvStorageService cvs) {

        this.service = service;
        this.current = current;
        this.apps = apps;
        this.cvs = cvs;
    }

    @GetMapping("/mine")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public List<ApplicationView> mine(Authentication a) {
        return service.mine(
                current.require(a).getId()
        );
    }

    @GetMapping("/mine/eligibility")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public List<ApplicationEligibilityView> mineEligibility(Authentication a) {
        return service.mineEligibility(current.require(a).getId());
    }

    @GetMapping("/mine/history")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public List<ApplicationHistoryView> mineHistory(Authentication a) {
        return service.mineHistory(current.require(a).getId());
    }

    @GetMapping("/mine/count")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public long mineCount(Authentication a) {
        return service.countMine(current.require(a).getId());
    }

    @PostMapping("/job/{jobId}")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public Application apply(
            @PathVariable Long jobId,
            @Valid @RequestBody ApplicationRequest r,
            Authentication a) {

        return service.apply(
                current.require(a).getId(),
                jobId,
                r.cvId(),
                r.coverLetter(),
                r.availableFrom()
        );
    }

    @PostMapping("/{id}/withdraw")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public Application withdraw(
            @PathVariable Long id,
            Authentication a) {

        Long employeeId =
                current.require(a).getId();

        Application application =
                apps.findByIdAndEmployeeId(
                        id,
                        employeeId
                ).orElseThrow(() ->
                        new java.util.NoSuchElementException(
                                "Application not found"
                        )
                );

        return service.change(
                application,
                "WITHDRAWN",
                employeeId,
                "Withdrawn by candidate",
                true
        );
    }

    @GetMapping("/job/{jobId}")
    @PreAuthorize("hasRole('RECRUITER')")
    public List<ApplicationView> forJob(
            @PathVariable Long jobId,
            Authentication a) {

        return service.forJob(
                jobId,
                current.require(a).getId()
        );
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('RECRUITER')")
    public ApplicationView forRecruiter(
            @PathVariable Long id,
            Authentication a) {

        return service.getForRecruiter(
                id,
                current.require(a).getId()
        );
    }

    @GetMapping("/{id}/cv")
    @PreAuthorize("hasRole('RECRUITER')")
    public ResponseEntity<byte[]> cv(
            @PathVariable Long id,
            Authentication a) throws Exception {

        Long recruiterId =
                current.require(a).getId();

        CvDownload download =
                service.cvForRecruiter(
                        id,
                        recruiterId,
                        cvs
                );

        HttpHeaders headers =
                new HttpHeaders();

        headers.setContentType(
                MediaType.APPLICATION_PDF
        );

        headers.setContentDisposition(
                ContentDisposition.inline()
                        .filename(
                                download.filename() == null
                                        ? "candidate-cv.pdf"
                                        : download.filename()
                        )
                        .build()
        );

        return ResponseEntity
                .ok()
                .headers(headers)
                .body(download.content());
    }

    @PostMapping("/{id}/status")
    @PreAuthorize("hasRole('RECRUITER')")
    public Application status(
            @PathVariable Long id,
            @RequestBody StatusRequest r,
            Authentication a) {

        return service.recruiterChange(
                id,
                current.require(a).getId(),
                r.status(),
                r.note()
        );
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('RECRUITER')")
    public ResponseEntity<Void> deleteByRecruiter(
            @PathVariable Long id,
            Authentication a) {

        service.deleteForRecruiter(
                id,
                current.require(a).getId()
        );

        return ResponseEntity.noContent().build();
    }
}
