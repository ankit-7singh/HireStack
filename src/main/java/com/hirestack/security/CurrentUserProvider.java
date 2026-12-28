//CurrentUserProvider.java
package com.hirestack.security;
import com.hirestack.entity.User;
import com.hirestack.repository.UserRepository;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
@Component public class CurrentUserProvider {
    private final UserRepository users;
    public CurrentUserProvider(UserRepository users){this.users=users;} public User require(Authentication a){if(a==null||!a.isAuthenticated())throw new org.springframework.security.authentication.AuthenticationCredentialsNotFoundException("Authentication required"); return users.findByEmail(a.getName()).orElseThrow();}}
