/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.FieldSource;

/** Plain HTTP requests through the facade: its own pages, its routes and its merged endpoints. */
class FacadeHttpIntegrationTest {

    @BeforeAll
    static void waitForStack() throws InterruptedException {
        Facade.waitUntilReady();
    }

    @Test
    void root_servesTheModernUi() throws Exception {
        HttpResponse<String> response = Facade.get("/");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("<title>VulnerableApp-Facade</title>");
    }

    @ParameterizedTest
    @FieldSource("org.sasanlabs.integration.Facade#APPLICATIONS")
    void vulnerabilityDefinitions_containWhatEachApplicationReports(String application)
            throws Exception {
        JsonNode own = Facade.getJson("/" + application + "/VulnerabilityDefinitions");
        JsonNode merged = Facade.getJson("/VulnerabilityDefinitions");

        assertThat(own).isNotEmpty();
        assertThat(merged.path(application)).isEqualTo(own);
    }

    @Test
    void scannerDast_containsTheGroundTruthOfThisApplication() throws Exception {
        JsonNode own = Facade.getJson("/VulnerableApp/scanner/dast");
        JsonNode merged = Facade.getJson("/scanner/dast");

        assertThat(own).isNotEmpty();
        assertThat(merged.path("VulnerableApp")).isEqualTo(own);
    }

    /** The level builds an absolute URL from the Host header, which the facade has to pass on. */
    @Test
    void levelRedirect_pointsBackToTheFacade() throws Exception {
        HttpResponse<String> response =
                Facade.get(
                        "/VulnerableApp/Http3xxStatusCodeBasedInjection/LEVEL_6?returnTo=/target");

        assertThat(response.statusCode()).isEqualTo(302);
        assertThat(response.headers().firstValue("Location")).hasValue(Facade.URL + "/target");
    }
}
