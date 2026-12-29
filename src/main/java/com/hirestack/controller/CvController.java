package com.hirestack.controller;

import com.hirestack.security.CurrentUserProvider;
import com.hirestack.service.CvStorageService;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.*;

@RestController
@RequestMapping("/api/cvs")
@PreAuthorize("hasRole('EMPLOYEE')")
public class CvController {
    final CvStorageService service;
    final CurrentUserProvider current;

    public CvController(CvStorageService s, CurrentUserProvider c) {
        service = s;
        current = c;
    }

    @GetMapping
    public Object mine(Authentication a) {
        return service.mine(current.require(a).getId());
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Object upload(Authentication a, @RequestPart("file") MultipartFile file) throws Exception {
        return service.upload(current.require(a).getId(), file);
    }

    @GetMapping("/{id}/download")
    public ResponseEntity<byte[]> download(@PathVariable Long id, Authentication a) throws Exception {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .body(service.read(current.require(a).getId(), id));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id, Authentication a) throws Exception {
        service.delete(current.require(a).getId(), id);
        return ResponseEntity.noContent().build();
    }
}
