/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.configuration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Spring 5 matched /LEVEL_1/ to /LEVEL_1; scanners rely on that. Boots the whole app so the test
 * also fails if the filter stops being registered, not only if it stops stripping the slash.
 */
@SpringBootTest
@AutoConfigureMockMvc
class TrailingSlashConfigurationTest {

    @Autowired private MockMvc mockMvc;

    @Test
    void levelUrlWithTrailingSlash_reachesTheHandler() throws Exception {
        mockMvc.perform(get("/AuthenticationVulnerability/LEVEL_1/")).andExpect(status().isOk());
    }
}
