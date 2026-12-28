package com.hirestack.config;

import com.hirestack.entity.User;
import com.hirestack.repository.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class AdminBootstrapRunner implements CommandLineRunner {
    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder encoder;
    @Value("${HIRESTACK_ADMIN_EMAIL}")
    String email;
    @Value("${HIRESTACK_ADMIN_PASSWORD}")
    String password;

    public AdminBootstrapRunner(UserRepository u, RoleRepository r, PasswordEncoder e) {
        users = u;
        roles = r;
        encoder = e;
    }

    public void run(String... args) {
        if (users.existsByEmail(email.toLowerCase()))
            return;
        User u = new User();
        u.setName("HireStack Admin");
        u.setEmail(email.toLowerCase());
        u.setPasswordHash(encoder.encode(password));
        u.setCountry("India");
        u.setCountryCode("+91");
        u.setPhoneNumber("9000000000");
        u.getRoles().add(roles.findByName("ADMIN").orElseThrow());
        users.save(u);
    }
}
