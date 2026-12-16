/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.benchmark;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.restclient.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

@Configuration
public class BenchmarkConfiguration {

    @Bean
    public RestTemplate benchmarkRestTemplate(
            RestTemplateBuilder builder,
            @Value("${benchmark.dast.ground-truth.connect-timeout-ms:5000}") long connectMs,
            @Value("${benchmark.dast.ground-truth.read-timeout-ms:10000}") long readMs) {
        return builder.connectTimeout(Duration.ofMillis(connectMs))
                .readTimeout(Duration.ofMillis(readMs))
                .build();
    }

    /**
     * Boot 4 auto-configures a Jackson 3 mapper only. The benchmark result files are written with
     * Jackson 2, as before, so their committed JSON stays byte-identical.
     */
    @Bean
    public ObjectMapper benchmarkObjectMapper() {
        return new ObjectMapper();
    }
}
