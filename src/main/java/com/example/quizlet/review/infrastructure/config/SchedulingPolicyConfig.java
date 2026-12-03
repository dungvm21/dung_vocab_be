package com.example.quizlet.review.infrastructure.config;

import com.example.quizlet.review.domain.service.ReviewSchedulingPolicy;
import com.example.quizlet.review.domain.service.Sm2SchedulingPolicy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wires the SRS scheduling strategy. Swapping the algorithm means
 * replacing this bean (the domain policy class itself stays pure).
 */
@Configuration
public class SchedulingPolicyConfig {

    @Bean
    public ReviewSchedulingPolicy reviewSchedulingPolicy() {
        return new Sm2SchedulingPolicy();
    }
}
