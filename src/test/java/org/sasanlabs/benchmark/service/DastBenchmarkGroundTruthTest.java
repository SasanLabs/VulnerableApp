/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.benchmark.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.sasanlabs.benchmark.model.BenchmarkResult;
import org.sasanlabs.benchmark.model.ScannerFindings;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.RestTemplate;

/**
 * The DAST benchmark reads its ground truth back from /scanner/dast as JSON. Uses the RestTemplate
 * of the running application, so the test fails if that JSON can no longer be read.
 */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext
class DastBenchmarkGroundTruthTest {

    @Autowired private MockMvc mockMvc;

    @Autowired private RestTemplate benchmarkRestTemplate;

    @Autowired private DastBenchmarkStrategy strategy;

    @Value("${benchmark.dast.ground-truth.url}")
    private String groundTruthUrl;

    @Test
    void compare_readsTheGroundTruthServedByTheApplication() throws Exception {
        String groundTruth =
                mockMvc.perform(get("/scanner/dast"))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        MockRestServiceServer server = MockRestServiceServer.bindTo(benchmarkRestTemplate).build();
        server.expect(requestTo(groundTruthUrl))
                .andRespond(withSuccess(groundTruth, MediaType.APPLICATION_JSON));

        BenchmarkResult result = strategy.compare(new ScannerFindings("test", List.of()));

        server.verify();
        assertThat(result.getTotalExpected()).isPositive();
        assertThat(result.getMissed()).isEqualTo(result.getTotalExpected());
    }
}
