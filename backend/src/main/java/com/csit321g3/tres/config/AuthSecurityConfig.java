package com.csit321g3.tres.config;

import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderNotFoundException;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
public class AuthSecurityConfig {
    @Bean PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }
    @Bean SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }
    @Bean CsrfTokenRepository csrfTokenRepository() { return new HttpSessionCsrfTokenRepository(); }

    // JSON login is handled by AuthService; do not create Boot's default user.
    @Bean AuthenticationManager authenticationManager() {
        return authentication -> { throw new ProviderNotFoundException("Use JSON login"); };
    }

    @Bean SecurityFilterChain authSecurity(HttpSecurity http,
            SecurityContextRepository contexts, CsrfTokenRepository csrfTokens,
            @Value("${aikademya.auth.allowed-origins:http://localhost:5173,http://127.0.0.1:5173}") List<String> origins) throws Exception {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(origins);
        cors.setAllowedMethods(List.of("GET", "POST", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Content-Type", "X-CSRF-TOKEN"));
        cors.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/auth/**", cors);
        CorsConfiguration accountCors = new CorsConfiguration(cors);
        accountCors.setAllowedMethods(List.of("GET", "PATCH", "OPTIONS"));
        source.registerCorsConfiguration("/api/account/**", accountCors);
        source.registerCorsConfiguration("/api/school-dashboard/**", cors);
        source.registerCorsConfiguration("/api/my-certificates/**", cors);
        source.registerCorsConfiguration("/api/assessment-attempts/*/diagnostic-result", cors);
        source.registerCorsConfiguration("/api/diagnostic-results/**", cors);
        source.registerCorsConfiguration("/api/my-learning-pathways/**", cors);
        source.registerCorsConfiguration("/api/competencies/*/modules", cors);
        source.registerCorsConfiguration("/api/images/**", cors);
        CorsConfiguration progressCors = new CorsConfiguration(cors);
        progressCors.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        source.registerCorsConfiguration("/api/module-progress/**", progressCors);
        source.registerCorsConfiguration("/api/admin/content/**", progressCors);
        String viewerPath = "/api/modules/*/lessons/**";
        CorsConfiguration viewerCors = new CorsConfiguration(cors);
        viewerCors.setAllowedMethods(List.of("GET", "PUT", "OPTIONS"));
        source.registerCorsConfiguration(viewerPath, viewerCors);

        // SchoolAccessService verifies current database roles and school assignments.
        // Unscoped identity CRUD must not let callers rewrite the roles/school used below.
        // Provision assignments through trusted database administration until a management flow exists.
        http.securityMatcher("/api/auth/**", "/api/account/**", "/api/school-dashboard/**", "/api/module-progress/**", viewerPath,
                "/api/users/**", "/api/user-roles/**", "/api/roles/**", "/api/schools/**",
                "/api/certificates/**", "/api/my-certificates/**",
                "/api/assessment-attempts/*/diagnostic-result", "/api/diagnostic-results/**",
                "/api/my-learning-pathways/**",
                "/api/competencies/*/modules", "/api/admin/content/**", "/api/images/**")
            .cors(config -> config.configurationSource(source))
            .csrf(config -> config.csrfTokenRepository(csrfTokens))
            .securityContext(config -> config.securityContextRepository(contexts))
            .authorizeHttpRequests(config -> config
                // Legacy CRUD accepts caller-chosen owners/codes without award checks.
                // Certificate issuance must use an owner-scoped, validated flow.
                .requestMatchers("/api/certificates/**").denyAll()
                .requestMatchers("/api/users/**", "/api/user-roles/**", "/api/roles/**", "/api/schools/**").denyAll()
                .requestMatchers("/api/auth/csrf", "/api/auth/login").permitAll()
                .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/auth/register").permitAll()
                .anyRequest().authenticated())
            .exceptionHandling(config -> config
                .authenticationEntryPoint((request, response, exception) -> response.setStatus(401))
                .accessDeniedHandler((request, response, exception) -> response.setStatus(403)))
            .logout(config -> config.logoutUrl("/api/auth/logout")
                .logoutSuccessHandler((request, response, authentication) -> response.setStatus(204)));
        return http.build();
    }
}
