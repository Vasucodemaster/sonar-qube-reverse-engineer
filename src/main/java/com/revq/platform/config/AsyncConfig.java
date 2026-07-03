package com.revq.platform.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

/**
 * Analysis runs (git clone + parse + sonar scan) are I/O and CPU heavy and can
 * take minutes on large repositories, so they run on a dedicated bounded pool
 * off the HTTP request thread. AnalysisController returns immediately with a
 * job id; the dashboard/API polls for status.
 */
@Configuration
public class AsyncConfig {

    @Bean(name = "analysisExecutor")
    public Executor analysisExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(20);
        executor.setThreadNamePrefix("revq-analysis-");
        executor.initialize();
        return executor;
    }
}
