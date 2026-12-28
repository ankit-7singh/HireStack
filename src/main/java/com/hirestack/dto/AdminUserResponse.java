package com.hirestack.dto;

import com.hirestack.entity.User;

public record AdminUserResponse(Long id, String name, String email, String status, String phone, String roles) {
    public static AdminUserResponse of(User u) {
        return new AdminUserResponse(u.getId(), u.getName(), u.getEmail(), u.getStatus(),
                u.getCountryCode() + " " + u.getPhoneNumber(),
                u.getRoles().stream().map(x -> x.getName()).sorted().reduce((a, b) -> a + ", " + b).orElse(""));
    }
}
