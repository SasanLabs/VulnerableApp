/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.benchmark.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/**
 * A scanner finding does not say which protocol it tested. If an HTTP and a WebSocket level had the
 * same URL, one finding could match both and increase the coverage twice.
 */
@SpringBootTest
@AutoConfigureMockMvc
class GroundTruthUrlOverlapTest {

    @Autowired private MockMvc mockMvc;

    @Value("${server.servlet.context-path}")
    private String contextPath;

    @Test
    void httpAndWebSocketLevels_haveDifferentUrls() throws Exception {
        String response =
                mockMvc.perform(get("/scanner/dast"))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        JsonNode groundTruth = new ObjectMapper().readTree(response);

        Set<String> httpUrls = normalizedUrls(groundTruth, "HTTP");
        Set<String> webSocketUrls = normalizedUrls(groundTruth, "WS");

        assertThat(httpUrls).isNotEmpty();
        assertThat(webSocketUrls).isNotEmpty().doesNotContainAnyElementsOf(httpUrls);
    }

    /** The URLs of one protocol, in the form the comparator uses. No protocol means HTTP. */
    private Set<String> normalizedUrls(JsonNode groundTruth, String protocol) {
        return StreamSupport.stream(groundTruth.spliterator(), false)
                .filter(entry -> protocol.equals(entry.path("protocol").asText("HTTP")))
                .map(entry -> entry.path("url").asText())
                .map(url -> DastBenchmarkStrategy.normalizeUrl(url, contextPath))
                .collect(Collectors.toSet());
    }
}
