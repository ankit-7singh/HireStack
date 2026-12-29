package com.hirestack.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public WebSecurityCustomizer publicStaticResources() {
        return web -> web.ignoring().requestMatchers(
                "/css/**",
                "/js/**",
                "/webjars/**",
                "/favicon.ico",
                "/logo.png",
                "/images/**"
        );
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http)
            throws Exception {

        CookieCsrfTokenRepository csrfRepository =
                CookieCsrfTokenRepository.withHttpOnlyFalse();

        CsrfTokenRequestAttributeHandler csrfRequestHandler =
                new CsrfTokenRequestAttributeHandler();

        http
            .exceptionHandling(exceptions -> exceptions.defaultAuthenticationEntryPointFor(
                new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED),
                request -> request.getServletPath().startsWith("/api/")
            ))
            .csrf(csrf -> csrf
                .csrfTokenRepository(csrfRepository)
                .csrfTokenRequestHandler(csrfRequestHandler)
                .ignoringRequestMatchers(
                    "/api/auth/login",
                    "/api/auth/register",
                    "/api/auth/verify-registration"
                )
            )

            .authorizeHttpRequests(auth -> auth

                // ---------------------------------------------
                // PUBLIC STATIC RESOURCES
                // ---------------------------------------------
                .requestMatchers(
                    "/",
                    "/index.html",
                    "/login.html",
                    "/register.html",
                    "/forgot-password.html",
                    "/reset-password.html"
                ).permitAll()

                // ---------------------------------------------
                // AUTHENTICATION
                // ---------------------------------------------
                .requestMatchers(
                    "/api/auth/login",
                    "/api/auth/register",
                    "/api/auth/verify-registration",
                    "/api/auth/csrf",
                    "/api/auth/forgot-password",
                    "/api/auth/reset-password"
                ).permitAll()

                .requestMatchers(
                    "/api/auth/logout"
                ).authenticated()

                .requestMatchers("/api/auth/me").permitAll()

                // ---------------------------------------------
                // ADMIN ONLY
                // ---------------------------------------------
                .requestMatchers(
                    "/admin.html",
                    "/api/admin/**"
                ).hasRole("ADMIN")

                // ---------------------------------------------
                // RECRUITER + ADMIN
                // ---------------------------------------------
                .requestMatchers(
                    "/recruiter.html",
                    "/create-job.html",
                    "/recruiter-applications.html",
                    "/api/jobs/mine"
                ).hasAnyRole("RECRUITER", "ADMIN")

                .requestMatchers(HttpMethod.GET, "/api/profile/candidates/**")
                    .hasAnyRole("ADMIN", "RECRUITER")

                // ---------------------------------------------
                // EMPLOYEE PROFILE + CV
                // ---------------------------------------------
                .requestMatchers(
                    "/profile.html",
                    "/cv.html",
                    "/applications.html",
                    "/api/profile/**",
                    "/api/cvs/**"
                ).hasRole("EMPLOYEE")

                // ---------------------------------------------
                // JOB BROWSING
                // ---------------------------------------------
                .requestMatchers(
                    "/jobs.html",
                    "/api/jobs"
                ).authenticated()

                // ---------------------------------------------
                // EMPLOYEE APPLICATIONS
                // ---------------------------------------------
                .requestMatchers(
                    "/api/applications/mine"
                ).hasRole("EMPLOYEE")

                .requestMatchers(
                    "/api/interviews/**"
                ).hasRole("RECRUITER")

                .anyRequest().authenticated()
            )

            .logout(logout -> logout
                .logoutUrl("/api/auth/logout")
                .logoutSuccessHandler((request, response, authentication) -> {
                    response.setStatus(204);
                })
                .invalidateHttpSession(true)
                .clearAuthentication(true)
                .deleteCookies("JSESSIONID", "SESSION", "XSRF-TOKEN")
            );

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration configuration)
            throws Exception {

        return configuration.getAuthenticationManager();
    }

}
