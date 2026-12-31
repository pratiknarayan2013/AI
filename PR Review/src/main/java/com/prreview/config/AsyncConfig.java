package com.prreview.config;

import java.util.concurrent.Executor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * Dedicated thread pool for PR review processing so webhook requests return
 * immediately (avoiding GitHub's ~10s delivery timeout) while the actual
 * diff fetch + LLM call + comment posting happens in the background.
 */
@Configuration
public class AsyncConfig {

    @Bean(name = "reviewExecutor")
    public Executor reviewExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(8);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("pr-review-");
        executor.initialize();
        return executor;
    }
}

