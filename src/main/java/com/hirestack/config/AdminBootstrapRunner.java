package com.hirestack.config;

import com.hirestack.entity.User;
import com.hirestack.repository.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Component
public class AdminBootstrapRunner {
    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);

    private final ObjectProvider<UserRepository> users;
    private final ObjectProvider<RoleRepository> roles;
    private final ObjectProvider<PasswordEncoder> encoders;

    @Value("${HIRESTACK_ADMIN_EMAIL}")
    String email;
    @Value("${HIRESTACK_ADMIN_PASSWORD}")
    String password;

    public AdminBootstrapRunner(
            ObjectProvider<UserRepository> users,
            ObjectProvider<RoleRepository> roles,
            ObjectProvider<PasswordEncoder> encoders) {
        this.users = users;
        this.roles = roles;
        this.encoders = encoders;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void runAfterHttpServerStarts() {
        CompletableFuture.runAsync(this::ensureAdmin)
                .exceptionally(error -> {
                    log.error("Unable to initialize the bootstrap admin account", error);
                    return null;
                });
    }

    private void ensureAdmin() {
        UserRepository userRepository = users.getObject();
        String normalizedEmail = email.toLowerCase();
        if (userRepository.existsByEmail(normalizedEmail)) return;

        User user = new User();
        user.setName("HireStack Admin");
        user.setEmail(normalizedEmail);
        user.setPasswordHash(encoders.getObject().encode(password));
        user.setCountry("India");
        user.setCountryCode("+91");
        user.setPhoneNumber("9000000000");
        user.getRoles().add(roles.getObject().findByName("ADMIN").orElseThrow());
        userRepository.save(user);
    }
}
