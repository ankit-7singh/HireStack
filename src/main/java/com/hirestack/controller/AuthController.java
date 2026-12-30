// AuthController.java
package com.hirestack.controller;

import com.hirestack.dto.LoginRequest;
import com.hirestack.dto.RegisterRequest;
import com.hirestack.entity.User;
import com.hirestack.repository.UserRepository;
import com.hirestack.service.AuthService;
import com.hirestack.service.AuditService;
import com.hirestack.service.EmailService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService auth;
    private final AuthenticationManager manager;
    private final AuditService audit;
    private final UserRepository users;
    private final EmailService email;

    public AuthController(
            AuthService auth,
            AuthenticationManager manager,
            AuditService audit,
            UserRepository users,
            EmailService email) {
        this.auth = auth;
        this.manager = manager;
        this.audit = audit;
        this.users = users;
        this.email = email;
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(
            @Valid @RequestBody RegisterRequest request) {

        try {
            auth.requestRegistrationOtp(request);
            return ResponseEntity.accepted().body(Map.of(
                    "message", "A verification code has been sent to your email. Enter it to create your account."
            ));

        } catch (IllegalArgumentException e) {
            return ResponseEntity
                    .badRequest()
                    .body(Map.of("message", e.getMessage()));
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("message", "Could not deliver the verification email. Check that the email address is correct and try again."));
        }
    }

    @org.springframework.web.bind.annotation.ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<?> invalidRegistration(MethodArgumentNotValidException exception) {
        String message = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getDefaultMessage())
                .filter(value -> value != null && !value.isBlank())
                .findFirst()
                .orElse("Please check the registration details and try again.");
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }

    @PostMapping("/verify-registration")
    public ResponseEntity<?> verifyRegistration(@RequestBody Map<String, String> request) {
        AuthService.RegistrationVerification verification = auth.verifyRegistrationOtp(
                request.get("email"),
                request.get("otp")
        );
        if (!verification.verified()) {
            return ResponseEntity.badRequest().body(Map.of("message", verification.message()));
        }

        User user = verification.user();
        email.notifyAccountCreatedAsync(user, "EMPLOYEE", false);

        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "id", user.getId(),
                "email", user.getEmail(),
                "role", "EMPLOYEE"
        ));
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(
            @RequestBody LoginRequest request,
            HttpServletRequest httpRequest) {

        try {
            var authentication = manager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            request.email(),
                            request.password()
                    )
            );

            var context =
                    SecurityContextHolder.createEmptyContext();

            context.setAuthentication(authentication);

            SecurityContextHolder.setContext(context);

            users.findByEmail(
                    request.email().trim().toLowerCase()
            ).ifPresent(u ->
                    audit.log(
                            u.getId(),
                            "LOGIN",
                            "USER",
                            u.getId(),
                            "Successful login"
                    )
            );

            httpRequest
                    .getSession(true)
                    .setAttribute(
                            HttpSessionSecurityContextRepository
                                    .SPRING_SECURITY_CONTEXT_KEY,
                            context
                    );

            return ResponseEntity.ok(
                    Map.of("authenticated", true)
            );

        } catch (AuthenticationException e) {

            if (e instanceof DisabledException || e.getCause() instanceof DisabledException) {
                return ResponseEntity
                        .status(HttpStatus.FORBIDDEN)
                        .body(
                                Map.of(
                                        "message",
                                        "Your account is locked out. Please contact the administrator."
                                )
                        );
            }

            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body(
                            Map.of(
                                    "message",
                                    "Invalid email or password"
                            )
                    );
        }
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<?> forgotPassword(
            @RequestBody Map<String, String> request) {

        String emailAddress = request.get("email");

        if (emailAddress == null || emailAddress.isBlank()) {
            return ResponseEntity
                    .badRequest()
                    .body(
                            Map.of(
                                    "message",
                                    "Email is required"
                            )
                    );
        }

        auth.requestPasswordReset(emailAddress);

        return ResponseEntity.ok(
                Map.of(
                        "message",
                        "If an account exists for this email, a password reset link has been sent."
                )
        );
    }

    @PostMapping("/reset-password")
    public ResponseEntity<?> resetPassword(
            @RequestBody Map<String, String> request) {

        String token = request.get("token");
        String password = request.get("password");

        try {
            auth.resetPassword(
                    token,
                    password
            );

            return ResponseEntity.ok(
                    Map.of(
                            "message",
                            "Password reset successfully."
                    )
            );

        } catch (IllegalArgumentException e) {

            return ResponseEntity
                    .badRequest()
                    .body(
                            Map.of(
                                    "message",
                                    e.getMessage()
                            )
                    );
        }
    }

    @GetMapping("/csrf")
    public Object csrf(
            org.springframework.security.web.csrf.CsrfToken token) {

        return Map.of(
                "token",
                token.getToken()
        );
    }

    @GetMapping("/me")
    public ResponseEntity<?> me(
            Authentication authentication,
            HttpServletRequest request) {

        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {

            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message", "Not authenticated"));
        }

        User user = users.findByEmail(authentication.getName())
                .filter(current -> "ACTIVE".equals(current.getStatus()))
                .orElse(null);

        if (user == null) {
            SecurityContextHolder.clearContext();
            var session = request.getSession(false);
            if (session != null) {
                session.invalidate();
            }
            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message", "Account is no longer active"));
        }

        List<String> roles = user.getRoles().stream()
                .map(role -> role.getName())
                .sorted()
                .toList();
        var authorities = roles.stream()
                .map(role -> new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_" + role))
                .toList();
        var refreshedAuthentication = UsernamePasswordAuthenticationToken.authenticated(
                authentication.getPrincipal(), null, authorities);
        refreshedAuthentication.setDetails(authentication.getDetails());
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(refreshedAuthentication);
        SecurityContextHolder.setContext(context);

        var session = request.getSession(false);
        if (session != null) {
            session.setAttribute(
                    HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                    context);
        }

        return ResponseEntity.ok(Map.of(
                "id", user.getId(),
                "name", user.getName(),
                "email", user.getEmail(),
                "roles", roles));
    }
}
