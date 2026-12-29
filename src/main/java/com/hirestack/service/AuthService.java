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
    private final PendingRegistrationRepository pendingRegistrations;
    private final EmailService email;
    private static final SecureRandom OTP_RANDOM = new SecureRandom();
    private static final int MAX_REGISTRATION_OTP_ATTEMPTS = 5;

    public AuthService(
            UserRepository u,
            RoleRepository r,
            PasswordEncoder e,
            PasswordResetTokenRepository rt,
            PendingRegistrationRepository pendingRegistrations,
            EmailService email) {
        users = u;
        roles = r;
        encoder = e;
        resetTokens = rt;
        this.pendingRegistrations = pendingRegistrations;
        this.email = email;
    }

    public void requestRegistrationOtp(RegisterRequest r) {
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

        LocalDateTime now = LocalDateTime.now();
        PendingRegistration pending = pendingRegistrations.findById(normalizedEmail)
                .orElseGet(PendingRegistration::new);
        if (pending.getEmail() != null && pending.getSentAt() != null
                && pending.getSentAt().isAfter(now.minusSeconds(60))) {
            throw new IllegalArgumentException("A verification code was just sent. Please wait a minute before requesting another.");
        }

        String otp = String.format("%06d", OTP_RANDOM.nextInt(1_000_000));
        pending.setEmail(normalizedEmail);
        pending.setName(r.name().trim());
        pending.setPasswordHash(encoder.encode(r.password()));
        pending.setCountry(r.country().trim());
        pending.setCountryCode(r.countryCode().trim());
        pending.setPhoneNumber(r.phoneNumber().replaceAll("\\s+", ""));
        pending.setOtpHash(encoder.encode(otp));
        pending.setExpiresAt(now.plusMinutes(10));
        pending.setSentAt(now);
        pending.setFailedAttempts(0);
        pendingRegistrations.save(pending);

        try {
            email.sendRegistrationOtpAsync(normalizedEmail, pending.getName(), otp);
        } catch (RuntimeException ex) {
            pendingRegistrations.deleteById(normalizedEmail);
            throw ex;
        }
    }

    @Transactional
    public RegistrationVerification verifyRegistrationOtp(String emailAddress, String otp) {
        if (emailAddress == null || emailAddress.isBlank() || otp == null || !otp.matches("\\d{6}")) {
            return RegistrationVerification.failed("Enter the six-digit code sent to your email.");
        }

        String normalizedEmail = emailAddress.trim().toLowerCase();
        PendingRegistration pending = pendingRegistrations.findById(normalizedEmail).orElse(null);
        if (pending == null) {
            return RegistrationVerification.failed("No pending registration was found. Request a new verification code.");
        }

        LocalDateTime now = LocalDateTime.now();
        if (pending.getExpiresAt().isBefore(now)) {
            pendingRegistrations.delete(pending);
            return RegistrationVerification.failed("That verification code has expired. Request a new code.");
        }
        if (pending.getFailedAttempts() >= MAX_REGISTRATION_OTP_ATTEMPTS) {
            return RegistrationVerification.failed("Too many incorrect codes. Request a new verification code later.");
        }
        if (!encoder.matches(otp, pending.getOtpHash())) {
            pending.setFailedAttempts(pending.getFailedAttempts() + 1);
            pendingRegistrations.save(pending);
            return RegistrationVerification.failed("That verification code is incorrect.");
        }

        if (users.existsByEmail(normalizedEmail)) {
            pendingRegistrations.delete(pending);
            return RegistrationVerification.failed("Email already registered.");
        }

        User u = new User();
        u.setName(pending.getName());
        u.setEmail(normalizedEmail);
        u.setPasswordHash(pending.getPasswordHash());
        u.setCountry(pending.getCountry());
        u.setCountryCode(pending.getCountryCode());
        u.setPhoneNumber(pending.getPhoneNumber());
        u.getRoles().add(
                roles.findByName("EMPLOYEE").orElseThrow()
        );

        User created = users.save(u);
        pendingRegistrations.delete(pending);
        return RegistrationVerification.success(created);
    }

    public record RegistrationVerification(User user, String message) {
        public static RegistrationVerification success(User user) {
            return new RegistrationVerification(user, null);
        }

        public static RegistrationVerification failed(String message) {
            return new RegistrationVerification(null, message);
        }

        public boolean verified() {
            return user != null;
        }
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
