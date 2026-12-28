package com.hirestack.controller;

import com.hirestack.security.CurrentUserProvider;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/me")
public class MeController {
    private final CurrentUserProvider current;

    public MeController(CurrentUserProvider c) {
        current = c;
    }

    @GetMapping
    public Object me(Authentication a) {
        var u = current.require(a);
        return java.util.Map.of("id", u.getId(), "name", u.getName(), "email", u.getEmail(), "status", u.getStatus(),
                "roles", u.getRoles().stream().map(r -> r.getName()).sorted().toList());
    }
}
