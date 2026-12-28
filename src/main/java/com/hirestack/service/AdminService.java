package com.hirestack.service;

import com.hirestack.entity.Role;
import com.hirestack.entity.User;
import com.hirestack.repository.RoleRepository;
import com.hirestack.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AdminService {

    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder encoder;
    private final AuditService audit;

    public AdminService(
            UserRepository users,
            RoleRepository roles,
            PasswordEncoder encoder,
            AuditService audit) {

        this.users = users;
        this.roles = roles;
        this.encoder = encoder;
        this.audit = audit;
    }

    public List<User> users() {
        return users.findAll();
    }

    public Long userId(String email) {
        return users.findByEmail(
                email.toLowerCase()
        ).orElseThrow().getId();
    }

    @Transactional
    public User setRole(
            Long actorId,
            Long id,
            String role) {

        User u = users.findById(id)
                .orElseThrow();

        String normalized =
                role == null
                        ? ""
                        : role.trim().toUpperCase();

        if (!List.of(
                "EMPLOYEE",
                "RECRUITER",
                "ADMIN"
        ).contains(normalized)) {

            throw new IllegalArgumentException(
                    "Invalid role"
            );
        }

        if ("ADMIN".equals(normalized)) {

            u.getRoles().clear();
            u.getRoles().add(
                    roleEntity(normalized)
            );

        } else {

            long activeAdmins =
                    users.findAll()
                            .stream()
                            .filter(x ->
                                    "ACTIVE".equals(
                                            x.getStatus()
                                    )
                            )
                            .filter(x ->
                                    x.getRoles()
                                            .stream()
                                            .anyMatch(r ->
                                                    "ADMIN".equals(
                                                            r.getName()
                                                    )
                                            )
                            )
                            .count();

            boolean currentlyAdmin =
                    u.getRoles()
                            .stream()
                            .anyMatch(r ->
                                    "ADMIN".equals(
                                            r.getName()
                                    )
                            );

            if (currentlyAdmin
                    && activeAdmins <= 1) {

                throw new IllegalArgumentException(
                        "Cannot remove the last active admin"
                );
            }

            u.getRoles().clear();
            u.getRoles().add(
                    roleEntity(normalized)
            );
        }

        User saved = users.save(u);

        audit.log(
                actorId,
                "USER_ROLE_CHANGED",
                "USER",
                id,
                "Role changed to " + normalized
        );

        return saved;
    }

    @Transactional
    public User create(
            Long actorId,
            String name,
            String email,
            String password,
            String countryCode,
            String phone,
            String role) {

        String normalizedEmail =
                email.trim().toLowerCase();

        if (users.existsByEmail(normalizedEmail)) {
            throw new IllegalArgumentException(
                    "Email already registered"
            );
        }

        String normalizedRole =
                role == null
                        ? ""
                        : role.trim().toUpperCase();

        if (!List.of(
                "EMPLOYEE",
                "RECRUITER",
                "ADMIN"
        ).contains(normalizedRole)) {

            throw new IllegalArgumentException(
                    "Invalid role"
            );
        }

        User u = new User();

        u.setName(name.trim());
        u.setEmail(normalizedEmail);
        u.setPasswordHash(
                encoder.encode(password)
        );
        u.setCountry("India");
        u.setCountryCode(
                countryCode.trim()
        );
        u.setPhoneNumber(
                phone.replaceAll("\\s+", "")
        );

        u.getRoles().add(
                roleEntity(normalizedRole)
        );

        User saved = users.save(u);

        audit.log(
                actorId,
                "USER_CREATED",
                "USER",
                saved.getId(),
                "Created "
                        + normalizedRole
                        + " account for "
                        + normalizedEmail
        );

        return saved;
    }

    @Transactional
    public void setStatus(
            Long actorId,
            Long id,
            String status) {

        User u = users.findById(id)
                .orElseThrow();

        String normalized =
                status == null
                        ? ""
                        : status.trim().toUpperCase();

        if (!List.of(
                "ACTIVE",
                "DISABLED"
        ).contains(normalized)) {

            throw new IllegalArgumentException(
                    "Status must be ACTIVE or DISABLED"
            );
        }

        if ("DISABLED".equals(normalized)
                && u.getRoles()
                        .stream()
                        .anyMatch(r ->
                                "ADMIN".equals(
                                        r.getName()
                                )
                        )) {

            long activeAdmins =
                    users.findAll()
                            .stream()
                            .filter(x ->
                                    "ACTIVE".equals(
                                            x.getStatus()
                                    )
                            )
                            .filter(x ->
                                    x.getRoles()
                                            .stream()
                                            .anyMatch(r ->
                                                    "ADMIN".equals(
                                                            r.getName()
                                                    )
                                            )
                            )
                            .count();

            if (activeAdmins <= 1) {
                throw new IllegalArgumentException(
                        "Cannot disable the last active admin"
                );
            }
        }

        u.setStatus(normalized);
        users.save(u);

        audit.log(
                actorId,
                "USER_STATUS_CHANGED",
                "USER",
                id,
                "Status changed to " + normalized
        );
    }

    @Transactional
    public void deleteUser(
            Long actorId,
            Long id) {

        User u = users.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "User not found"
                        )
                );

        if ("DELETED".equals(u.getStatus())) {
            throw new IllegalArgumentException(
                    "User is already deleted"
            );
        }

        boolean isAdmin =
                u.getRoles()
                        .stream()
                        .anyMatch(r ->
                                "ADMIN".equals(
                                        r.getName()
                                )
                        );

        if (isAdmin) {

            long activeAdmins =
                    users.findAll()
                            .stream()
                            .filter(x ->
                                    "ACTIVE".equals(
                                            x.getStatus()
                                    )
                            )
                            .filter(x ->
                                    x.getRoles()
                                            .stream()
                                            .anyMatch(r ->
                                                    "ADMIN".equals(
                                                            r.getName()
                                                    )
                                            )
                            )
                            .count();

            if (activeAdmins <= 1) {
                throw new IllegalArgumentException(
                        "Cannot delete the last active admin"
                );
            }
        }

        /*
         * Soft delete + release the original email so the user
         * can register again with the same email address while
         * keeping all applications, CVs, and audit logs intact.
         */
        String originalEmail = u.getEmail();
        String archivedEmail = "deleted_" + u.getId() + "_" + System.currentTimeMillis() + "_" + originalEmail;
        if (archivedEmail.length() > 255) {
            archivedEmail = archivedEmail.substring(0, 255);
        }

        u.setEmail(archivedEmail);
        u.setStatus("DELETED");
        users.save(u);

        audit.log(
                actorId,
                "USER_DELETED",
                "USER",
                id,
                "User account marked as deleted: "
                        + originalEmail
        );
    }

    private Role roleEntity(String role) {
        return roles.findByName(role)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Role not configured: " + role
                        )
                );
    }
}