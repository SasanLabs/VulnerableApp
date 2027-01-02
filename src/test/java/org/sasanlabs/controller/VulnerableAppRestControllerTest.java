/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.lang.reflect.Method;
import java.net.URI;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.sasanlabs.beans.ScannerResponseBean;
import org.sasanlabs.benchmark.model.ExpectedIssue;
import org.sasanlabs.benchmark.service.IExpectedIssuesProvider;
import org.sasanlabs.internal.utility.Protocol;
import org.sasanlabs.service.IEndPointsInformationProvider;
import org.sasanlabs.vulnerability.types.VulnerabilityType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.RequestMethod;

/**
 * Covers the bare {@code /scanner} endpoint, its {@code /scanner/dast} replacement (same body, only
 * the deprecation headers differ) and the {@code /scanner/sast} ground-truth endpoint.
 *
 * <p>Driven through {@link MockMvc} rather than by calling the controller methods directly, so that
 * the request mappings and the serialised field names are covered too. Those are the contract the
 * other applications copy, and a direct method call can see neither of them.
 */
@ExtendWith(MockitoExtension.class)
class VulnerableAppRestControllerTest {

    @Mock private IEndPointsInformationProvider endPointsInformationProvider;

    @Mock private IExpectedIssuesProvider expectedIssuesProvider;

    private VulnerableAppRestController controller;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        controller =
                new VulnerableAppRestController(
                        endPointsInformationProvider, expectedIssuesProvider);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    private void givenDastGroundTruth() throws Exception {
        givenDastGroundTruth(
                Collections.singletonList(VulnerabilityType.ERROR_BASED_SQL_INJECTION));
    }

    private void givenDastGroundTruth(List<VulnerabilityType> types) throws Exception {
        givenDastGroundTruth(types, Protocol.HTTP);
    }

    private void givenDastGroundTruth(List<VulnerabilityType> types, Protocol protocol)
            throws Exception {
        when(endPointsInformationProvider.getScannerRelatedEndPointInformation(anyString()))
                .thenReturn(
                        Collections.singletonList(
                                new ScannerResponseBean(
                                        "http://localhost:9090/VulnerableApp/SQLInjection/LEVEL_1",
                                        "LEVEL_1",
                                        RequestMethod.GET,
                                        protocol,
                                        types)));
    }

    @Test
    void bareScanner_returnsGroundTruth_andIsMarkedDeprecated() throws Exception {
        givenDastGroundTruth();

        MvcResult result =
                mockMvc.perform(
                                get(URI.create("http://localhost:9090/VulnerableApp/scanner"))
                                        .contextPath("/VulnerableApp"))
                        .andExpect(status().isOk())
                        .andExpect(header().string("Deprecation", "@1786896221"))
                        .andExpect(header().string("Sunset", "Thu, 30 Sep 2027 23:59:59 GMT"))
                        .andExpect(
                                header().string(
                                                "Link",
                                                "<http://localhost:9090/VulnerableApp/scanner/dast>;"
                                                        + " rel=\"successor-version\""))
                        .andExpect(jsonPath("$[0].variant").value("LEVEL_1"))
                        .andReturn();

        String deprecation = result.getResponse().getHeader("Deprecation");
        String sunset = result.getResponse().getHeader("Sunset");

        assertNotNull(deprecation);
        assertTrue(deprecation.startsWith("@"));
        assertNotNull(sunset);

        long deprecationTimestamp = Long.parseLong(deprecation.substring(1));
        Instant deprecationDate = Instant.ofEpochSecond(deprecationTimestamp);

        Instant sunsetDate =
                ZonedDateTime.parse(sunset, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant();

        assertTrue(
                !sunsetDate.isBefore(deprecationDate),
                "Sunset must not be earlier than Deprecation");
    }

    @Test
    void deprecationLink_pointsAtTheHostThatWasActuallyCalled() throws Exception {
        givenDastGroundTruth();

        mockMvc.perform(
                        get(URI.create("https://vulnerableapp.example:8443/VulnerableApp/scanner"))
                                .contextPath("/VulnerableApp"))
                .andExpect(
                        header().string(
                                        "Link",
                                        "<https://vulnerableapp.example:8443/VulnerableApp/scanner"
                                                + "/dast>; rel=\"successor-version\""));
    }

    /**
     * The {@code Deprecation} and {@code Link} headers are the signal a scanner sees; this is the
     * one a caller in Java sees, so that an IDE or a compiler flags the old method too. Nothing
     * about a request can observe it, which is why it is asserted by reflection: without this test,
     * dropping the annotation leaves every other test green.
     */
    @Test
    void bareScannerMethod_isMarkedDeprecatedForRemoval() throws Exception {
        Method bareScanner =
                VulnerableAppRestController.class.getMethod(
                        "getScannerRelatedInformation", HttpServletRequest.class);
        Deprecated deprecated = bareScanner.getAnnotation(Deprecated.class);

        assertNotNull(deprecated, "the bare /scanner method must carry @Deprecated");
        assertTrue(
                deprecated.forRemoval(), "the deprecation must announce that the path goes away");

        Method dast =
                VulnerableAppRestController.class.getMethod(
                        "getDastScannerRelatedInformation", HttpServletRequest.class);
        assertNull(
                dast.getAnnotation(Deprecated.class),
                "the replacement endpoint must not be deprecated");
    }

    @Test
    void dastEndpoint_isMapped_andCarriesNoDeprecationMarker() throws Exception {
        givenDastGroundTruth();

        mockMvc.perform(get(URI.create("http://localhost:9090/scanner/dast")))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("Deprecation"))
                .andExpect(header().doesNotExist("Sunset"))
                .andExpect(header().doesNotExist("Link"))
                .andExpect(jsonPath("$[0].variant").value("LEVEL_1"));
    }

    @Test
    void dastEndpoint_servesTheSameBytesAsBareScanner() throws Exception {
        givenDastGroundTruth();

        String bare =
                mockMvc.perform(get(URI.create("http://localhost:9090/scanner")))
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        String dast =
                mockMvc.perform(get(URI.create("http://localhost:9090/scanner/dast")))
                        .andReturn()
                        .getResponse()
                        .getContentAsString();

        assertEquals(bare, dast);
    }

    @Test
    void bothEndpoints_buildTheApplicationUrlFromTheIncomingRequest() throws Exception {
        givenDastGroundTruth();

        mockMvc.perform(
                get(URI.create("https://10.0.0.5:443/VulnerableApp/scanner"))
                        .contextPath("/VulnerableApp"));
        mockMvc.perform(
                get(URI.create("https://10.0.0.5:443/VulnerableApp/scanner/dast"))
                        .contextPath("/VulnerableApp"));

        ArgumentCaptor<String> appUrl = ArgumentCaptor.forClass(String.class);
        verify(endPointsInformationProvider, times(2))
                .getScannerRelatedEndPointInformation(appUrl.capture());
        for (String url : appUrl.getAllValues()) {
            assertEquals("https://10.0.0.5:443/VulnerableApp/", url);
        }
    }

    @Test
    void sastEndpoint_isMapped_andReturnsEveryRowTheProviderHolds() throws Exception {
        when(expectedIssuesProvider.getExpectedIssues()).thenReturn(twoExpectedIssues());

        mockMvc.perform(get("/scanner/sast"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("Deprecation"))
                .andExpect(header().doesNotExist("Sunset"))
                .andExpect(content().contentTypeCompatibleWith("application/json"))
                .andExpect(jsonPath("$.length()").value(2));
    }

    /**
     * The field names are the cross-application contract settled on issue #725: {@code type} rather
     * than the Java property name {@code vulnerabilityType}, and {@code numberOfSources} and {@code
     * lineCount} included. VulnerableApp-php and VulnerableApp-jsp follow whatever shape lands
     * here, so a rename has to break a test.
     */
    @Test
    void sastEndpoint_serialisesTheAgreedFieldNames() throws Exception {
        when(expectedIssuesProvider.getExpectedIssues()).thenReturn(twoExpectedIssues());

        mockMvc.perform(get("/scanner/sast"))
                .andExpect(jsonPath("$[0].cwe").value("CWE-89"))
                .andExpect(jsonPath("$[0].type").value("SQL Injection"))
                .andExpect(jsonPath("$[0].filePath").value("src/main/java/Foo.java"))
                .andExpect(jsonPath("$[0].line").value(40))
                .andExpect(jsonPath("$[0].numberOfSources").value(1))
                .andExpect(jsonPath("$[0].lineCount").value(1))
                .andExpect(jsonPath("$[1].lineCount").value(4))
                .andExpect(jsonPath("$[0].vulnerabilityType").doesNotExist());
    }

    @Test
    void sastEndpoint_handsBackTheProvidersListUnchanged() throws Exception {
        List<ExpectedIssue> groundTruth = twoExpectedIssues();
        when(expectedIssuesProvider.getExpectedIssues()).thenReturn(groundTruth);

        assertSame(groundTruth, controller.getSastScannerRelatedInformation());
    }

    /**
     * Called directly rather than through {@link MockMvc}: the point is that the controller lets a
     * read failure out instead of turning it into an empty list, and MockMvc would wrap it in a
     * servlet exception before it could be asserted on.
     */
    @Test
    void sastEndpoint_propagatesAGroundTruthReadFailure() throws Exception {
        when(expectedIssuesProvider.getExpectedIssues()).thenThrow(new IOException("boom"));

        assertThrows(IOException.class, () -> controller.getSastScannerRelatedInformation());
    }

    @Test
    void dastEndpoint_returnsSortedAndDeduplicatedCweAndWascIds() throws Exception {
        givenDastGroundTruth(
                Arrays.asList(
                        VulnerabilityType.BLIND_SQL_INJECTION,
                        VulnerabilityType.REFLECTED_XSS,
                        VulnerabilityType.PERSISTENT_XSS));

        mockMvc.perform(get("/scanner/dast"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].cweIds").isArray())
                .andExpect(jsonPath("$[0].wascIds").isArray())
                .andExpect(jsonPath("$[0].cweIds.length()").value(2))
                .andExpect(jsonPath("$[0].wascIds.length()").value(2))
                .andExpect(jsonPath("$[0].cweIds[0]").value(79))
                .andExpect(jsonPath("$[0].cweIds[1]").value(89))
                .andExpect(jsonPath("$[0].wascIds[0]").value(8))
                .andExpect(jsonPath("$[0].wascIds[1]").value(19))
                .andExpect(jsonPath("$[0].vulnerabilities").isArray())
                .andExpect(jsonPath("$[0].vulnerabilities.length()").value(3))
                .andExpect(jsonPath("$[0].vulnerabilities[0].label").value("BLIND_SQL_INJECTION"))
                .andExpect(jsonPath("$[0].vulnerabilities[0].cweIds[0]").value(89))
                .andExpect(jsonPath("$[0].vulnerabilities[0].wascIds[0]").value(19))
                .andExpect(jsonPath("$[0].vulnerabilities[1].label").value("REFLECTED_XSS"))
                .andExpect(jsonPath("$[0].vulnerabilities[1].cweIds[0]").value(79))
                .andExpect(jsonPath("$[0].vulnerabilities[1].wascIds[0]").value(8))
                .andExpect(jsonPath("$[0].vulnerabilities[2].label").value("PERSISTENT_XSS"))
                .andExpect(jsonPath("$[0].vulnerabilities[2].cweIds[0]").value(79))
                .andExpect(jsonPath("$[0].vulnerabilities[2].wascIds[0]").value(8));
    }

    @Test
    void dastEndpoint_excludesInvalidIdsAndKeepsPartialMappings() throws Exception {
        givenDastGroundTruth(
                Arrays.asList(
                        VulnerabilityType.SAMPLE_VULNERABILITY,
                        VulnerabilityType.UNRESTRICTED_FILE_UPLOAD));

        mockMvc.perform(get("/scanner/dast"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].cweIds").isArray())
                .andExpect(jsonPath("$[0].wascIds").isArray())
                .andExpect(jsonPath("$[0].cweIds.length()").value(1))
                .andExpect(jsonPath("$[0].cweIds[0]").value(434))
                .andExpect(jsonPath("$[0].wascIds.length()").value(0))
                .andExpect(jsonPath("$[0].vulnerabilities.length()").value(2))
                .andExpect(jsonPath("$[0].vulnerabilities[0].label").value("SAMPLE_VULNERABILITY"))
                .andExpect(jsonPath("$[0].vulnerabilities[0].cweIds.length()").value(0))
                .andExpect(jsonPath("$[0].vulnerabilities[0].wascIds.length()").value(0))
                .andExpect(
                        jsonPath("$[0].vulnerabilities[1].label").value("UNRESTRICTED_FILE_UPLOAD"))
                .andExpect(jsonPath("$[0].vulnerabilities[1].cweIds[0]").value(434))
                .andExpect(jsonPath("$[0].vulnerabilities[1].wascIds.length()").value(0));
    }

    @Test
    void dastEndpoint_deduplicatesRepeatedVulnerabilityTypes() throws Exception {
        givenDastGroundTruth(
                Arrays.asList(VulnerabilityType.REFLECTED_XSS, VulnerabilityType.REFLECTED_XSS));

        mockMvc.perform(get("/scanner/dast"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].vulnerabilities.length()").value(1))
                .andExpect(jsonPath("$[0].vulnerabilities[0].label").value("REFLECTED_XSS"))
                .andExpect(jsonPath("$[0].vulnerabilities[0].cweIds[0]").value(79))
                .andExpect(jsonPath("$[0].vulnerabilities[0].wascIds[0]").value(8));
    }

    @Test
    void dastEndpoint_returnsEmptyArraysWhenAllIdsAreInvalid() throws Exception {
        givenDastGroundTruth(Collections.singletonList(VulnerabilityType.SAMPLE_VULNERABILITY));

        mockMvc.perform(get("/scanner/dast"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].cweIds").isArray())
                .andExpect(jsonPath("$[0].wascIds").isArray())
                .andExpect(jsonPath("$[0].cweIds.length()").value(0))
                .andExpect(jsonPath("$[0].wascIds.length()").value(0));
    }

    @Test
    void dastEndpoint_returnsEmptyArraysWhenVulnerabilityTypesAreNull() throws Exception {
        givenDastGroundTruth(null);

        mockMvc.perform(get("/scanner/dast"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].cweIds").isArray())
                .andExpect(jsonPath("$[0].wascIds").isArray())
                .andExpect(jsonPath("$[0].cweIds.length()").value(0))
                .andExpect(jsonPath("$[0].wascIds.length()").value(0))
                .andExpect(jsonPath("$[0].vulnerabilities").isArray())
                .andExpect(jsonPath("$[0].vulnerabilities.length()").value(0));
    }

    @Test
    void dastEndpoint_preservesExistingFieldsAndIncludesHttpProtocol() throws Exception {
        givenDastGroundTruth();

        mockMvc.perform(get("/scanner/dast"))
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$[0].url")
                                .value("http://localhost:9090/VulnerableApp/SQLInjection/LEVEL_1"))
                .andExpect(jsonPath("$[0].method").value("GET"))
                .andExpect(jsonPath("$[0].variant").value("LEVEL_1"))
                .andExpect(jsonPath("$[0].protocol").value("HTTP"))
                .andExpect(jsonPath("$[0].vulnerabilityTypes").isArray())
                .andExpect(jsonPath("$[0].vulnerabilityTypes.length()").value(1))
                .andExpect(
                        jsonPath("$[0].vulnerabilityTypes[0]").value("ERROR_BASED_SQL_INJECTION"))
                .andExpect(jsonPath("$[0].cweIds").isArray())
                .andExpect(jsonPath("$[0].wascIds").isArray())
                .andExpect(jsonPath("$[0].cweIds.length()").value(1))
                .andExpect(jsonPath("$[0].wascIds.length()").value(1))
                .andExpect(jsonPath("$[0].cweIds[0]").isNumber())
                .andExpect(jsonPath("$[0].wascIds[0]").isNumber());
    }

    @Test
    void dastEndpoint_preservesWebSocketProtocol() throws Exception {
        givenDastGroundTruth(
                Collections.singletonList(VulnerabilityType.ERROR_BASED_SQL_INJECTION),
                Protocol.WS);

        mockMvc.perform(get("/scanner/dast"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].protocol").value("WS"));
    }

    private static List<ExpectedIssue> twoExpectedIssues() {
        return Arrays.asList(
                new ExpectedIssue("CWE-89", "SQL Injection", "src/main/java/Foo.java", 40, 1),
                new ExpectedIssue("CWE-79", "Reflected XSS", "src/main/java/Bar.java", 42, 3, 4));
    }
}
