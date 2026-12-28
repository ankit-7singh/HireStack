//HireStackUserDeatailsService.java
package com.hirestack.security;
import com.hirestack.entity.User;
import com.hirestack.repository.UserRepository;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class HireStackUserDetailsService implements UserDetailsService {

    private final UserRepository users;

    public HireStackUserDetailsService(UserRepository users) {
        this.users = users;
    }

    @Override
    public UserDetails loadUserByUsername(String email)
            throws UsernameNotFoundException {

        User u = users.findByEmail(email)
                .orElseThrow(() ->
                        new UsernameNotFoundException("Invalid credentials"));

        if (!"ACTIVE".equals(u.getStatus())) {
            throw new DisabledException("Account disabled");
        }

        return org.springframework.security.core.userdetails.User
                .withUsername(u.getEmail())
                .password(u.getPasswordHash())
                .authorities(u.getRoles().stream()
                        .map(r -> new SimpleGrantedAuthority("ROLE_" + r.getName()))
                        .toList())
                .build();
    }
}