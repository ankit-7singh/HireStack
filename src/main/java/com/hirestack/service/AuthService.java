package com.hirestack.service;

import com.hirestack.dto.RegisterRequest;
import com.hirestack.entity.*;
import com.hirestack.repository.*;
import com.hirestack.util.PhoneValidator;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Optional;

@Service
public class AuthService {

    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder encoder;
    private final PasswordResetTokenRepository resetTokens;
    private final EmailService email;

    public AuthService(
            UserRepository u,
            RoleRepository r,
            PasswordEncoder e,
            PasswordResetTokenRepository rt,
            EmailService email) {
        users = u;
        roles = r;
        encoder = e;
        resetTokens = rt;
        this.email = email;
    }

    @Transactional
    public User register(RegisterRequest r) {
        String normalizedEmail = r.email().trim().toLowerCase();

        Optional<User> existing = users.findByEmail(normalizedEmail);
        if (existing.isPresent()) {
            if ("DISABLED".equals(existing.get().getStatus())) {
                throw new IllegalArgumentException(
                        "Your account is locked out. Please contact the administrator.");
            }
            throw new IllegalArgumentException("Email already registered");
        }

        if (!PhoneValidator.valid(r.countryCode(), r.phoneNumber()))
            throw new IllegalArgumentException("Invalid phone number");

        User u = new User();
        u.setName(r.name().trim());
        u.setEmail(normalizedEmail);
        u.setPasswordHash(encoder.encode(r.password()));
        u.setCountry(r.country());
        u.setCountryCode(r.countryCode());
        u.setPhoneNumber(r.phoneNumber().replaceAll("\\s+", ""));
        u.getRoles().add(
                roles.findByName("EMPLOYEE").orElseThrow()
        );

        return users.save(u);
    }

    @Transactional
    public void requestPasswordReset(String emailAddress) {

        if (emailAddress == null || emailAddress.isBlank()) {
            return;
        }

        String emailValue =
                emailAddress.trim().toLowerCase();

        users.findByEmail(emailValue)
                .filter(user -> "ACTIVE".equals(user.getStatus()))
                .ifPresent(user -> {

                    // Invalidate any previous reset token
                    resetTokens.deleteByUserId(user.getId());

                    byte[] bytes = new byte[32];
                    new SecureRandom().nextBytes(bytes);

                    String rawToken =
                            Base64.getUrlEncoder()
                                    .withoutPadding()
                                    .encodeToString(bytes);

                    PasswordResetToken resetToken =
                            new PasswordResetToken();

                    resetToken.setUserId(user.getId());
                    resetToken.setTokenHash(
                            hashToken(rawToken)
                    );
                    resetToken.setExpiresAt(
                            LocalDateTime.now().plusMinutes(15)
                    );

                    resetTokens.save(resetToken);

                    email.sendPasswordReset(
                            user,
                            rawToken
                    );
                });
    }

    @Transactional
    public void resetPassword(
            String rawToken,
            String newPassword) {

        if (rawToken == null || rawToken.isBlank()) {
            throw new IllegalArgumentException(
                    "Invalid password reset token"
            );
        }

        if (newPassword == null || newPassword.length() < 8) {
            throw new IllegalArgumentException(
                    "Password must contain at least 8 characters"
            );
        }

        PasswordResetToken resetToken =
                resetTokens.findByTokenHash(
                        hashToken(rawToken)
                ).orElseThrow(() ->
                        new IllegalArgumentException(
                                "Invalid or expired password reset token"
                        )
                );

        if (resetToken.getUsedAt() != null
                || resetToken.getExpiresAt()
                        .isBefore(LocalDateTime.now())) {

            throw new IllegalArgumentException(
                    "Invalid or expired password reset token"
            );
        }

        User user = users.findById(
                resetToken.getUserId()
        ).orElseThrow(() ->
                new IllegalArgumentException(
                        "Invalid password reset token"
                )
        );

        if (!"ACTIVE".equals(user.getStatus())) {
            throw new IllegalArgumentException(
                    "Your account is locked out. Please contact the administrator."
            );
        }

        user.setPasswordHash(
                encoder.encode(newPassword)
        );

        users.save(user);

        // Mark token as used so it cannot be reused
        resetToken.setUsedAt(
                LocalDateTime.now()
        );

        resetTokens.save(resetToken);
    }

    private String hashToken(String token) {
        try {
            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash =
                    digest.digest(
                            token.getBytes(StandardCharsets.UTF_8)
                    );

            StringBuilder result =
                    new StringBuilder();

            for (byte b : hash) {
                result.append(
                        String.format("%02x", b)
                );
            }

            return result.toString();

        } catch (Exception e) {
            throw new IllegalStateException(
                    "Unable to process password reset token",
                    e
            );
        }
    }
}