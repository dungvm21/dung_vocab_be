package com.example.quizlet.support;

import com.example.quizlet.identity.infrastructure.adapter.out.security.JwtAuthenticationFilter;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.security.core.userdetails.UserDetailsService;

/**
 * Test wiring for {@code @WebMvcTest} slices that import the real
 * {@code SecurityConfig}. Provides a REAL {@link JwtAuthenticationFilter}
 * (no bearer header → straight {@code chain.doFilter}) backed by the
 * mocked {@code JwtService} / {@code UserDetailsService} beans.
 *
 * A plain Mockito mock of the filter must NOT be registered as a bean: its
 * {@code doFilter} never invokes the chain, so every request dies in the
 * filter and returns an empty response.
 */
@TestConfiguration(proxyBeanMethods = false)
public class WebTestConfig {

    @Bean
    public JwtAuthenticationFilter jwtAuthenticationFilter(
            com.example.quizlet.identity.infrastructure.adapter.out.security.JwtService jwtService,
            UserDetailsService userDetailsService) {
        return new JwtAuthenticationFilter(jwtService, userDetailsService);
    }
}
