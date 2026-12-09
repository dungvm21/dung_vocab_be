package com.example.quizlet.identity.infrastructure.config;

import com.example.quizlet.identity.infrastructure.adapter.out.security.AppUserDetailsService;
import com.example.quizlet.identity.infrastructure.adapter.out.security.JwtAuthenticationFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

/**
 * Central Spring Security configuration: stateless JWT, BCrypt password
 * hashing, public read access to decks, everything else authenticated.
 */
@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final AppUserDetailsService userDetailsService;

    /**
     * The filter is injected here as a method parameter (not as a constructor
     * field) so it does not depend on this configuration class during bean
     * creation — breaking the dependency cycle with the UserDetailsService bean.
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   JwtAuthenticationFilter jwtAuthenticationFilter) throws Exception {
        http
                .csrf(csrf -> csrf.disable()) // Stateless API — no cookies, no CSRF surface.
                .cors(Customizer.withDefaults()) // picks up the corsConfigurationSource bean below
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // Registration & login are open.
                        .requestMatchers("/api/auth/**").permitAll()
                        // Study tracks per-user progress — always needs a JWT.
                        // MUST come before the public GET rule below.
                        .requestMatchers("/api/decks/*/study/**").authenticated()
                        // "My decks" and "favorite decks" need the caller identity —
                        // MUST come before the public GET rule below, which would
                        // otherwise match them.
                        .requestMatchers(HttpMethod.GET, "/api/decks/me").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/decks/favorites").authenticated()
                        // Anyone (including anonymous) may read public decks & search.
                        .requestMatchers(HttpMethod.GET, "/api/decks/**").permitAll()
                        // Everything else requires a valid JWT.
                        .anyRequest().authenticated())
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public DaoAuthenticationProvider authenticationProvider(PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        return provider;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * CORS restricted to explicit origins (exact scheme + host, no trailing
     * slash). Browsers reject a wildcard origin on credentialed requests, and
     * a wildcard is not a valid production posture anyway.
     *
     * <p>The list is injected as a method parameter (like the JWT filter
     * above) — {@code @Value} on a field would not survive Lombok's
     * {@code @RequiredArgsConstructor} constructor wiring. Comma-separated
     * values in the property become list elements.
     *
     * <p>Dev default: {@code http://localhost:4200} (Angular dev server).
     * Production sets {@code app.cors.allowed-origins} via the {@code prod}
     * profile (application-prod.properties → CORS_ALLOWED_ORIGINS env var).
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource(
            @Value("${app.cors.allowed-origins:http://localhost:4200}") List<String> allowedOrigins) {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(allowedOrigins);
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
