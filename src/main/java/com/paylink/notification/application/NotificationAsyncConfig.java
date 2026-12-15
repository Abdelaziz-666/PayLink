package com.paylink.notification.application;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

/**
 * A small dedicated thread pool for sending notifications, so a slow provider never uses the
 * threads that serve payment requests (ADR-002).
 */
@Configuration
@EnableAsync
public class NotificationAsyncConfig {

    public static final String EXECUTOR_NAME = "notificationExecutor";

    @Bean(name = EXECUTOR_NAME)
    public Executor notificationExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(500);
        executor.setThreadNamePrefix("notification-");
        executor.initialize();
        return executor;
    }
}
