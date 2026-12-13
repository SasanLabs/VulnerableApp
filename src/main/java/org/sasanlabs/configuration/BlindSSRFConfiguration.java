/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.configuration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * Configures the thread pool which sends the sample webhook events of the asynchronous Blind SSRF
 * levels of {@link org.sasanlabs.service.vulnerability.ssrf.SSRFVulnerability}. The queue is
 * bounded, so the events that arrive while the pool and the queue are full are rejected instead of
 * piling up.
 */
@Profile("unsafe")
@Configuration
public class BlindSSRFConfiguration {

    public static final String BLIND_SSRF_TASK_EXECUTOR = "blindSsrfTaskExecutor";

    @Bean(BLIND_SSRF_TASK_EXECUTOR)
    public ThreadPoolTaskExecutor blindSsrfTaskExecutor(
            @Value("${vulnerableapp.blind-ssrf.executor.core-pool-size:2}") int corePoolSize,
            @Value("${vulnerableapp.blind-ssrf.executor.max-pool-size:10}") int maxPoolSize,
            @Value("${vulnerableapp.blind-ssrf.executor.queue-capacity:100}") int queueCapacity) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(corePoolSize);
        executor.setMaxPoolSize(maxPoolSize);
        executor.setQueueCapacity(queueCapacity);
        executor.setThreadNamePrefix("blind-ssrf-");
        return executor;
    }
}
