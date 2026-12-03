package com.example.quizlet.shared.infrastructure.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/** Enables @Async so event listeners (e.g. mail sending) run off-thread. */
@Configuration
@EnableAsync
public class AsyncConfig {
}
