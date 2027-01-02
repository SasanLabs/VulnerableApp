/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.benchmark.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.sasanlabs.beans.ScannerResponseBean;
import org.sasanlabs.benchmark.model.BenchmarkResult;
import org.sasanlabs.benchmark.model.Finding;
import org.sasanlabs.benchmark.model.ScannerFindings;
import org.sasanlabs.internal.utility.Protocol;
import org.sasanlabs.vulnerability.types.VulnerabilityType;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.client.RestTemplate;

@ExtendWith(MockitoExtension.class)
class DastBenchmarkStrategyTest {

    private static final String CONTEXT_PATH = "/VulnerableApp";

    private static final String GROUND_TRUTH_URL = "http://localhost:9090/VulnerableApp/scanner";

    @Mock private RestTemplate restTemplate;

    private DastBenchmarkStrategy strategy;

    @BeforeEach
    void setUp() {
        strategy = new DastBenchmarkStrategy(restTemplate, GROUND_TRUTH_URL, CONTEXT_PATH);
    }

    private void stubGroundTruth(ScannerResponseBean... beans) {
        when(restTemplate.getForObject(eq(GROUND_TRUTH_URL), any(Class.class))).thenReturn(beans);
    }

    @Test
    void perfectMatch_yields100Coverage() throws Exception {
        stubGroundTruth(
                unsecure(
                        "http://localhost:9090/VulnerableApp/SQLInjection/LEVEL_1",
                        VulnerabilityType.BLIND_SQL_INJECTION),
                unsecure(
                        "http://localhost:9090/VulnerableApp/XSS/LEVEL_1",
                        VulnerabilityType.REFLECTED_XSS));

        BenchmarkResult result =
                strategy.compare(
                        input(
                                "ZAP",
                                new Finding("/SQLInjection/LEVEL_1", "BLIND_SQL_INJECTION"),
                                new Finding("/XSS/LEVEL_1", "REFLECTED_XSS")));

        assertThat(result.getCoverage()).isEqualTo(100.0);
        assertThat(result.getTotalExpected()).isEqualTo(2);
        assertThat(result.getDetected()).isEqualTo(2);
        assertThat(result.getMissed()).isZero();
        assertThat(result.getUnmatched()).isZero();
        assertThat(result.getMissedItems()).isEmpty();
        assertThat(result.getUnmatchedItems()).isEmpty();
    }

    @Test
    void allMissed_yieldsZeroCoverageAndNoUnmatched() throws Exception {
        stubGroundTruth(
                unsecure(
                        "http://localhost:9090/VulnerableApp/SQLInjection/LEVEL_1",
                        VulnerabilityType.BLIND_SQL_INJECTION),
                unsecure(
                        "http://localhost:9090/VulnerableApp/XSS/LEVEL_1",
                        VulnerabilityType.REFLECTED_XSS));

        BenchmarkResult result = strategy.compare(input("ZAP"));

        assertThat(result.getCoverage()).isEqualTo(0.0);
        assertThat(result.getTotalExpected()).isEqualTo(2);
        assertThat(result.getDetected()).isZero();
        assertThat(result.getMissed()).isEqualTo(2);
        assertThat(result.getUnmatched()).isZero();
        assertThat(result.getMissedItems())
                .extracting(Finding::getUrl, Finding::getType)
                .containsExactlyInAnyOrder(
                        tuple("/SQLInjection/LEVEL_1", "BLIND_SQL_INJECTION"),
                        tuple("/XSS/LEVEL_1", "REFLECTED_XSS"));
    }

    @Test
    void mixedDetectedMissedAndUnmatched() throws Exception {
        stubGroundTruth(
                unsecure(
                        "http://localhost:9090/VulnerableApp/SQLInjection/LEVEL_1",
                        VulnerabilityType.BLIND_SQL_INJECTION),
                unsecure(
                        "http://localhost:9090/VulnerableApp/XSS/LEVEL_1",
                        VulnerabilityType.REFLECTED_XSS),
                unsecure(
                        "http://localhost:9090/VulnerableApp/CommandInjection/LEVEL_1",
                        VulnerabilityType.COMMAND_INJECTION));

        BenchmarkResult result =
                strategy.compare(
                        input(
                                "ZAP",
                                new Finding("/SQLInjection/LEVEL_1", "BLIND_SQL_INJECTION"),
                                new Finding("/PathTraversal/LEVEL_1", "PATH_TRAVERSAL")));

        assertThat(result.getTotalExpected()).isEqualTo(3);
        assertThat(result.getDetected()).isEqualTo(1);
        assertThat(result.getMissed()).isEqualTo(2);
        assertThat(result.getUnmatched()).isEqualTo(1);
        assertThat(result.getCoverage())
                .isCloseTo(33.33, org.assertj.core.data.Offset.offset(0.01));
        assertThat(result.getUnmatchedItems())
                .extracting(Finding::getUrl, Finding::getType)
                .containsExactly(tuple("/PathTraversal/LEVEL_1", "PATH_TRAVERSAL"));
        assertThat(result.getDetectedItems())
                .extracting(Finding::getUrl, Finding::getType, Finding::getCwe)
                .containsExactly(tuple("/SQLInjection/LEVEL_1", "BLIND_SQL_INJECTION", "CWE-89"));
        assertThat(result.getMissedItems())
                .extracting(Finding::getUrl)
                .containsExactlyInAnyOrder("/XSS/LEVEL_1", "/CommandInjection/LEVEL_1");
    }

    @Test
    void findingAgainstSecureUrl_isCountedAsFalsePositive_notUnmatched() throws Exception {
        stubGroundTruth(
                unsecure(
                        "http://localhost:9090/VulnerableApp/SQLInjection/LEVEL_1",
                        VulnerabilityType.BLIND_SQL_INJECTION),
                secure(
                        "http://localhost:9090/VulnerableApp/SQLInjection/LEVEL_2",
                        VulnerabilityType.BLIND_SQL_INJECTION));

        BenchmarkResult result =
                strategy.compare(
                        input("ZAP", new Finding("/SQLInjection/LEVEL_2", "BLIND_SQL_INJECTION")));

        assertThat(result.getTotalExpected()).isEqualTo(1);
        assertThat(result.getDetected()).isZero();
        assertThat(result.getMissed()).isEqualTo(1);
        assertThat(result.getUnmatched()).isZero();
        assertThat(result.getMetrics().getTruePositives()).isZero();
        assertThat(result.getMetrics().getFalseNegatives()).isEqualTo(1);
        assertThat(result.getMetrics().getFalsePositives()).isEqualTo(1);
        assertThat(result.getMetrics().getTrueNegatives()).isZero();
        assertThat(result.getMetrics().getFalsePositiveRate()).isEqualTo(1.0);
        assertThat(result.getMetrics().getPrecision()).isEqualTo(0.0);
        assertThat(result.getMetrics().getRecall()).isEqualTo(0.0);
        assertThat(result.getMetrics().getF1Score()).isEqualTo(0.0);
    }

    @Test
    void emptyFindingsList_allExpectedAreMissed() throws Exception {
        stubGroundTruth(
                unsecure(
                        "http://localhost:9090/VulnerableApp/SQLInjection/LEVEL_1",
                        VulnerabilityType.BLIND_SQL_INJECTION));

        BenchmarkResult result =
                strategy.compare(new ScannerFindings("ZAP", Collections.emptyList()));

        assertThat(result.getTotalExpected()).isEqualTo(1);
        assertThat(result.getDetected()).isZero();
        assertThat(result.getMissed()).isEqualTo(1);
        assertThat(result.getUnmatched()).isZero();
        assertThat(result.getCoverage()).isEqualTo(0.0);
    }

    @Test
    void emptyExpected_yieldsZeroCoverageAndAllFindingsBecomeUnmatched() throws Exception {
        stubGroundTruth();

        BenchmarkResult result =
                strategy.compare(
                        input("ZAP", new Finding("/SQLInjection/LEVEL_1", "BLIND_SQL_INJECTION")));

        assertThat(result.getTotalExpected()).isZero();
        assertThat(result.getDetected()).isZero();
        assertThat(result.getMissed()).isZero();
        assertThat(result.getUnmatched()).isEqualTo(1);
        assertThat(result.getCoverage()).isEqualTo(0.0);
    }

    @Test
    void typeMatchIsCaseInsensitive() throws Exception {
        stubGroundTruth(
                unsecure(
                        "http://localhost:9090/VulnerableApp/SQLInjection/LEVEL_1",
                        VulnerabilityType.BLIND_SQL_INJECTION));

        BenchmarkResult result =
                strategy.compare(
                        input("ZAP", new Finding("/SQLInjection/LEVEL_1", "blind_sql_injection")));

        assertThat(result.getDetected()).isEqualTo(1);
        assertThat(result.getUnmatched()).isZero();
    }

    @Test
    void cweMatch_detectsEvenWhenScannerEmitsForeignTypeName() throws Exception {
        stubGroundTruth(
                unsecure(
                        "http://localhost:9090/VulnerableApp/SQLInjection/LEVEL_1",
                        VulnerabilityType.BLIND_SQL_INJECTION));

        Finding scannerFinding =
                new Finding(
                        "/SQLInjection/LEVEL_1",
                        "SQL Injection - Boolean Based",
                        null,
                        null,
                        "CWE-89");

        BenchmarkResult result = strategy.compare(input("ZAP", scannerFinding));

        assertThat(result.getDetected()).isEqualTo(1);
        assertThat(result.getMissed()).isZero();
        assertThat(result.getUnmatched()).isZero();
    }

    @Test
    void cweOnlyFinding_isDetected() throws Exception {
        stubGroundTruth(
                unsecure(
                        "http://localhost:9090/VulnerableApp/XSS/LEVEL_1",
                        VulnerabilityType.REFLECTED_XSS));

        Finding scannerFinding = new Finding("/XSS/LEVEL_1", null, null, null, "79");

        BenchmarkResult result = strategy.compare(input("ZAP", scannerFinding));

        assertThat(result.getDetected()).isEqualTo(1);
        assertThat(result.getUnmatched()).isZero();
    }

    @Test
    void wascOnlyFinding_isDetected() throws Exception {
        stubGroundTruth(
                unsecure(
                        "http://localhost:9090/VulnerableApp/PathTraversal/LEVEL_1",
                        VulnerabilityType.PATH_TRAVERSAL));

        Finding scannerFinding =
                new Finding("/PathTraversal/LEVEL_1", null, null, null, null, "33");

        BenchmarkResult result = strategy.compare(input("ZAP", scannerFinding));

        assertThat(result.getDetected()).isEqualTo(1);
        assertThat(result.getUnmatched()).isZero();
    }

    @Test
    void nonPositiveGroundTruthIds_doNotMatchFindings() throws Exception {
        stubGroundTruth(unsecure("/sample", VulnerabilityType.SAMPLE_VULNERABILITY));

        BenchmarkResult result =
                strategy.compare(
                        input(
                                "ZAP",
                                new Finding("/sample", null, null, null, "CWE-1"),
                                new Finding("/sample", null, null, null, null, "1")));

        assertThat(result.getDetected()).isZero();
        assertThat(result.getMissed()).isEqualTo(1);
        assertThat(result.getUnmatched()).isEqualTo(2);
    }

    @Test
    void typeNameMatchesWhenGroundTruthIdsAreNonPositive() throws Exception {
        stubGroundTruth(unsecure("/sample", VulnerabilityType.SAMPLE_VULNERABILITY));

        BenchmarkResult result =
                strategy.compare(input("ZAP", new Finding("/sample", "SAMPLE_VULNERABILITY")));

        assertThat(result.getDetected()).isEqualTo(1);
        assertThat(result.getMissed()).isZero();
        assertThat(result.getUnmatched()).isZero();
    }

    @Test
    void cweMismatchOnDifferentUrl_isStillUnmatched() throws Exception {
        stubGroundTruth(
                unsecure(
                        "http://localhost:9090/VulnerableApp/SQLInjection/LEVEL_1",
                        VulnerabilityType.BLIND_SQL_INJECTION));

        Finding scannerFinding =
                new Finding("/SomeOtherEndpoint/LEVEL_1", null, null, null, "CWE-89");

        BenchmarkResult result = strategy.compare(input("ZAP", scannerFinding));

        assertThat(result.getDetected()).isZero();
        assertThat(result.getUnmatched()).isEqualTo(1);
    }

    @Test
    void cweAndTypeBothCorrect_countsAsOneDetection() throws Exception {
        stubGroundTruth(
                unsecure(
                        "http://localhost:9090/VulnerableApp/SQLInjection/LEVEL_1",
                        VulnerabilityType.BLIND_SQL_INJECTION));

        Finding scannerFinding =
                new Finding("/SQLInjection/LEVEL_1", "BLIND_SQL_INJECTION", null, null, "CWE-89");

        BenchmarkResult result = strategy.compare(input("ZAP", scannerFinding));

        assertThat(result.getTotalExpected()).isEqualTo(1);
        assertThat(result.getDetected()).isEqualTo(1);
        assertThat(result.getUnmatched()).isZero();
    }

    @Test
    void methodStrictMatch_whenScannerEmitsMatchingMethod() throws Exception {
        stubGroundTruth(
                unsecure(
                        "http://localhost:9090/VulnerableApp/SQLInjection/LEVEL_1",
                        RequestMethod.GET,
                        VulnerabilityType.BLIND_SQL_INJECTION));

        Finding scannerFinding =
                new Finding(
                        "/SQLInjection/LEVEL_1",
                        "BLIND_SQL_INJECTION",
                        null,
                        null,
                        null,
                        null,
                        "GET");

        BenchmarkResult result = strategy.compare(input("ZAP", scannerFinding));

        assertThat(result.getDetected()).isEqualTo(1);
        assertThat(result.getUnmatched()).isZero();
    }

    @Test
    void methodMismatch_isUnmatched() throws Exception {
        stubGroundTruth(
                unsecure(
                        "http://localhost:9090/VulnerableApp/SQLInjection/LEVEL_1",
                        RequestMethod.GET,
                        VulnerabilityType.BLIND_SQL_INJECTION));

        Finding scannerFinding =
                new Finding(
                        "/SQLInjection/LEVEL_1",
                        "BLIND_SQL_INJECTION",
                        null,
                        null,
                        null,
                        null,
                        "POST");

        BenchmarkResult result = strategy.compare(input("ZAP", scannerFinding));

        assertThat(result.getDetected()).isZero();
        assertThat(result.getUnmatched()).isEqualTo(1);
        assertThat(result.getUnmatchedItems())
                .extracting(Finding::getMethod)
                .containsExactly("POST");
    }

    @Test
    void methodOmitted_matchesAnyGroundTruthMethod() throws Exception {
        stubGroundTruth(
                unsecure(
                        "http://localhost:9090/VulnerableApp/SQLInjection/LEVEL_1",
                        RequestMethod.POST,
                        VulnerabilityType.BLIND_SQL_INJECTION));

        BenchmarkResult result =
                strategy.compare(
                        input("ZAP", new Finding("/SQLInjection/LEVEL_1", "BLIND_SQL_INJECTION")));

        assertThat(result.getDetected()).isEqualTo(1);
        assertThat(result.getUnmatched()).isZero();
    }

    @Test
    void groundTruthFetchFailure_isWrappedInIOException() {
        when(restTemplate.getForObject(eq(GROUND_TRUTH_URL), any(Class.class)))
                .thenThrow(new org.springframework.web.client.ResourceAccessException("connect"));

        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () ->
                                strategy.compare(
                                        input(
                                                "ZAP",
                                                new Finding(
                                                        "/SQLInjection/LEVEL_1",
                                                        "BLIND_SQL_INJECTION"))))
                .isInstanceOf(java.io.IOException.class)
                .hasMessageContaining(GROUND_TRUTH_URL);
    }

    @Test
    void numericIdNormalization_acceptsCweDashAndBareDigits() {
        assertThat(DastBenchmarkStrategy.normalizeNumericId("CWE-89")).isEqualTo("89");
        assertThat(DastBenchmarkStrategy.normalizeNumericId("cwe-89")).isEqualTo("89");
        assertThat(DastBenchmarkStrategy.normalizeNumericId("89")).isEqualTo("89");
        assertThat(DastBenchmarkStrategy.normalizeNumericId(" 89 ")).isEqualTo("89");
        assertThat(DastBenchmarkStrategy.normalizeNumericId("cwe89")).isEqualTo("89");
        assertThat(DastBenchmarkStrategy.normalizeNumericId("WASC-08")).isEqualTo("8");
        assertThat(DastBenchmarkStrategy.normalizeNumericId("CWE-089")).isEqualTo("89");
        assertThat(DastBenchmarkStrategy.normalizeNumericId("00079")).isEqualTo("79");
        assertThat(DastBenchmarkStrategy.normalizeNumericId(null)).isEmpty();
        assertThat(DastBenchmarkStrategy.normalizeNumericId("not-a-number")).isEmpty();
    }

    @Test
    void urlNormalization_acceptsAbsoluteRelativeAndContextStrippedForms() {
        assertThat(
                        DastBenchmarkStrategy.normalizeUrl(
                                "http://localhost:9090/VulnerableApp/SQLInjection/LEVEL_1",
                                CONTEXT_PATH))
                .isEqualTo("/SQLInjection/LEVEL_1");
        assertThat(
                        DastBenchmarkStrategy.normalizeUrl(
                                "/VulnerableApp/SQLInjection/LEVEL_1", CONTEXT_PATH))
                .isEqualTo("/SQLInjection/LEVEL_1");
        assertThat(DastBenchmarkStrategy.normalizeUrl("/SQLInjection/LEVEL_1", CONTEXT_PATH))
                .isEqualTo("/SQLInjection/LEVEL_1");
        assertThat(DastBenchmarkStrategy.normalizeUrl("/SQLInjection/LEVEL_1/", CONTEXT_PATH))
                .isEqualTo("/SQLInjection/LEVEL_1");
        assertThat(
                        DastBenchmarkStrategy.normalizeUrl(
                                "/SQLInjection/LEVEL_1?attack=1' OR 1=1--", CONTEXT_PATH))
                .isEqualTo("/SQLInjection/LEVEL_1");
    }

    /**
     * The context path is configuration, not a constant, so the same collapsing has to work for a
     * deployment served anywhere else. Under a hardcoded {@code /VulnerableApp} the absolute and
     * context-relative forms below would key differently and stop matching each other.
     */
    @Test
    void urlNormalization_stripsWhicheverContextPathTheAppIsServedUnder() {
        assertThat(
                        DastBenchmarkStrategy.normalizeUrl(
                                "https://10.0.0.5:443/customCtx/SQLInjection/LEVEL_1",
                                "/customCtx"))
                .isEqualTo("/SQLInjection/LEVEL_1");
        assertThat(
                        DastBenchmarkStrategy.normalizeUrl(
                                "/customCtx/SQLInjection/LEVEL_1", "/customCtx"))
                .isEqualTo("/SQLInjection/LEVEL_1");
        assertThat(DastBenchmarkStrategy.normalizeUrl("/customCtx", "/customCtx")).isEqualTo("/");

        // A root deployment has an empty context path and must strip nothing.
        assertThat(DastBenchmarkStrategy.normalizeUrl("/SQLInjection/LEVEL_1", ""))
                .isEqualTo("/SQLInjection/LEVEL_1");
        assertThat(DastBenchmarkStrategy.normalizeUrl("/SQLInjection/LEVEL_1", null))
                .isEqualTo("/SQLInjection/LEVEL_1");
    }

    private static final String WS_URL = "ws://localhost:9090/VulnerableApp/ws/XSS/LEVEL_1";

    private static ScannerResponseBean webSocket(
            String url, RequestMethod method, VulnerabilityType... types) {
        return new ScannerResponseBean(url, "UNSECURE", method, Protocol.WS, Arrays.asList(types));
    }

    private static Finding finding(
            String url, String type, String cwe, String wasc, String method) {
        return new Finding(url, type, null, null, cwe, wasc, method);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"GET", "POST", "delete", " "})
    void webSocketEntryMatchesOnUrlWhateverTheFindingMethod(String method) throws Exception {
        stubGroundTruth(webSocket(WS_URL, RequestMethod.GET, VulnerabilityType.REFLECTED_XSS));

        BenchmarkResult result =
                strategy.compare(
                        input(
                                "ZAP",
                                finding("/ws/XSS/LEVEL_1", "REFLECTED_XSS", null, null, method)));

        assertThat(result.getCoverage()).isEqualTo(100.0);
        assertThat(result.getDetected()).isEqualTo(1);
        assertThat(result.getUnmatched()).isZero();
    }

    @Test
    void webSocketEntryMatchesOnCweOrWascAlone() throws Exception {
        stubGroundTruth(webSocket(WS_URL, RequestMethod.GET, VulnerabilityType.PATH_TRAVERSAL));

        BenchmarkResult byCwe =
                strategy.compare(
                        input("ZAP", finding("/ws/XSS/LEVEL_1", null, "CWE-22", null, "GET")));
        BenchmarkResult byWasc =
                strategy.compare(input("ZAP", finding("/ws/XSS/LEVEL_1", null, null, "33", null)));

        assertThat(byCwe.getDetected()).isEqualTo(1);
        assertThat(byWasc.getDetected()).isEqualTo(1);
    }

    @Test
    void webSocketEntryIsReportedWithoutItsHandshakeMethod() throws Exception {
        stubGroundTruth(webSocket(WS_URL, RequestMethod.GET, VulnerabilityType.REFLECTED_XSS));

        BenchmarkResult result = strategy.compare(input("ZAP"));

        assertThat(result.getMissedItems())
                .extracting(Finding::getUrl, Finding::getType, Finding::getMethod)
                .containsExactly(tuple("/ws/XSS/LEVEL_1", "REFLECTED_XSS", null));
    }

    @Test
    void webSocketEntriesDifferingOnlyByMethodCountOnce() throws Exception {
        stubGroundTruth(
                webSocket(WS_URL, RequestMethod.GET, VulnerabilityType.REFLECTED_XSS),
                webSocket(WS_URL, RequestMethod.POST, VulnerabilityType.REFLECTED_XSS));

        BenchmarkResult result = strategy.compare(input("ZAP"));

        assertThat(result.getTotalExpected()).isEqualTo(1);
    }

    @Test
    void httpAndWebSocketEntriesBothCountTowardCoverage() throws Exception {
        stubGroundTruth(
                unsecure(
                        "http://localhost:9090/VulnerableApp/XSS/LEVEL_1",
                        VulnerabilityType.REFLECTED_XSS),
                webSocket(WS_URL, RequestMethod.GET, VulnerabilityType.REFLECTED_XSS));

        BenchmarkResult result =
                strategy.compare(input("ZAP", new Finding("/XSS/LEVEL_1", "REFLECTED_XSS")));

        assertThat(result.getTotalExpected()).isEqualTo(2);
        assertThat(result.getDetected()).isEqualTo(1);
        assertThat(result.getCoverage()).isEqualTo(50.0);
        assertThat(result.getMissedItems())
                .extracting(Finding::getUrl)
                .containsExactly("/ws/XSS/LEVEL_1");
    }

    @Test
    void httpEntryStillChecksTheMethodWhenWebSocketsArePresent() throws Exception {
        stubGroundTruth(
                unsecure(
                        "http://localhost:9090/VulnerableApp/XSS/LEVEL_1",
                        RequestMethod.GET,
                        VulnerabilityType.REFLECTED_XSS),
                webSocket(WS_URL, RequestMethod.GET, VulnerabilityType.REFLECTED_XSS));

        BenchmarkResult result =
                strategy.compare(
                        input("ZAP", finding("/XSS/LEVEL_1", "REFLECTED_XSS", null, null, "POST")));

        assertThat(result.getDetected()).isZero();
        assertThat(result.getUnmatched()).isEqualTo(1);
    }

    @Test
    void groundTruthWithoutProtocolIsTreatedAsHttp() throws Exception {
        stubGroundTruth(
                new ScannerResponseBean(
                        "http://localhost:9090/VulnerableApp/XSS/LEVEL_1",
                        "UNSECURE",
                        RequestMethod.GET,
                        null,
                        Arrays.asList(VulnerabilityType.REFLECTED_XSS)));

        BenchmarkResult wrongMethod =
                strategy.compare(
                        input("ZAP", finding("/XSS/LEVEL_1", "REFLECTED_XSS", null, null, "POST")));
        BenchmarkResult rightMethod =
                strategy.compare(
                        input("ZAP", finding("/XSS/LEVEL_1", "REFLECTED_XSS", null, null, "GET")));

        assertThat(wrongMethod.getDetected()).isZero();
        assertThat(rightMethod.getDetected()).isEqualTo(1);
        assertThat(rightMethod.getDetectedItems().get(0).getMethod()).isEqualTo("GET");
    }

    @Test
    void secureWebSocketEntryIsNotExpected() throws Exception {
        stubGroundTruth(
                new ScannerResponseBean(
                        WS_URL,
                        "SECURE",
                        RequestMethod.GET,
                        Protocol.WS,
                        Arrays.asList(VulnerabilityType.REFLECTED_XSS)));

        BenchmarkResult result =
                strategy.compare(input("ZAP", new Finding("/ws/XSS/LEVEL_1", "REFLECTED_XSS")));

        assertThat(result.getTotalExpected()).isZero();
        assertThat(result.getUnmatched()).isZero();
        assertThat(result.getMetrics().getFalsePositives()).isEqualTo(1);
    }

    @Test
    void metrics_standardScoring_andCleanSecureLevels() throws Exception {
        stubGroundTruth(
                unsecure(
                        "http://localhost:9090/VulnerableApp/SQLInjection/LEVEL_1",
                        VulnerabilityType.BLIND_SQL_INJECTION),
                unsecure(
                        "http://localhost:9090/VulnerableApp/XSS/LEVEL_1",
                        VulnerabilityType.REFLECTED_XSS),
                secure(
                        "http://localhost:9090/VulnerableApp/SQLInjection/LEVEL_2",
                        VulnerabilityType.BLIND_SQL_INJECTION),
                secure(
                        "http://localhost:9090/VulnerableApp/XSS/LEVEL_2",
                        VulnerabilityType.REFLECTED_XSS));

        BenchmarkResult clean =
                strategy.compare(
                        input(
                                "ZAP",
                                new Finding("/SQLInjection/LEVEL_1", "BLIND_SQL_INJECTION"),
                                new Finding("/OutOfScope/LEVEL_1", "PATH_TRAVERSAL")));

        assertThat(clean.getUnmatched()).isEqualTo(1);
        assertThat(clean.getMetrics().getTruePositives()).isEqualTo(1);
        assertThat(clean.getMetrics().getFalseNegatives()).isEqualTo(1);
        assertThat(clean.getMetrics().getFalsePositives()).isZero();
        assertThat(clean.getMetrics().getTrueNegatives()).isEqualTo(2);
        assertThat(clean.getMetrics().getPrecision()).isEqualTo(1.0);
        assertThat(clean.getMetrics().getRecall()).isEqualTo(0.5);
        assertThat(clean.getMetrics().getFalsePositiveRate()).isEqualTo(0.0);
        assertThat(clean.getMetrics().getF1Score())
                .isCloseTo(2.0 / 3.0, org.assertj.core.data.Offset.offset(1e-6));
    }

    @Test
    void metrics_noisyScanner_andZeroDenominators() throws Exception {
        stubGroundTruth(
                unsecure(
                        "http://localhost:9090/VulnerableApp/SQLInjection/LEVEL_1",
                        VulnerabilityType.BLIND_SQL_INJECTION),
                secure(
                        "http://localhost:9090/VulnerableApp/SQLInjection/LEVEL_2",
                        VulnerabilityType.BLIND_SQL_INJECTION),
                secure(
                        "http://localhost:9090/VulnerableApp/XSS/LEVEL_2",
                        VulnerabilityType.REFLECTED_XSS));

        BenchmarkResult noisy =
                strategy.compare(
                        input(
                                "NoisyScanner",
                                new Finding("/SQLInjection/LEVEL_1", "BLIND_SQL_INJECTION"),
                                new Finding("/SQLInjection/LEVEL_2", "BLIND_SQL_INJECTION")));

        assertThat(noisy.getMetrics().getTruePositives()).isEqualTo(1);
        assertThat(noisy.getMetrics().getFalseNegatives()).isZero();
        assertThat(noisy.getMetrics().getFalsePositives()).isEqualTo(1);
        assertThat(noisy.getMetrics().getTrueNegatives()).isEqualTo(1);
        assertThat(noisy.getMetrics().getPrecision()).isEqualTo(0.5);
        assertThat(noisy.getMetrics().getRecall()).isEqualTo(1.0);
        assertThat(noisy.getMetrics().getFalsePositiveRate()).isEqualTo(0.5);
        assertThat(noisy.getMetrics().getF1Score())
                .isCloseTo(2.0 / 3.0, org.assertj.core.data.Offset.offset(1e-6));

        stubGroundTruth();
        BenchmarkResult empty = strategy.compare(input("EmptyScanner"));
        assertThat(empty.getMetrics().getPrecision()).isEqualTo(0.0);
        assertThat(empty.getMetrics().getRecall()).isEqualTo(0.0);
        assertThat(empty.getMetrics().getFalsePositiveRate()).isEqualTo(0.0);
        assertThat(empty.getMetrics().getF1Score()).isEqualTo(0.0);
    }

    @Test
    void webSocketSchemeFindingUrlIsNormalised() throws Exception {
        stubGroundTruth(webSocket(WS_URL, RequestMethod.GET, VulnerabilityType.REFLECTED_XSS));

        BenchmarkResult result =
                strategy.compare(
                        input(
                                "ZAP",
                                new Finding(
                                        "wss://localhost:9090/VulnerableApp/ws/XSS/LEVEL_1/?t=1",
                                        "reflected_xss")));

        assertThat(result.getDetected()).isEqualTo(1);
    }

    private static ScannerResponseBean unsecure(String url, VulnerabilityType... types) {
        return unsecure(url, RequestMethod.GET, types);
    }

    private static ScannerResponseBean unsecure(
            String url, RequestMethod method, VulnerabilityType... types) {
        return new ScannerResponseBean(
                url, "UNSECURE", method, Protocol.HTTP, Arrays.asList(types));
    }

    private static ScannerResponseBean secure(String url, VulnerabilityType... types) {
        return new ScannerResponseBean(
                url, "SECURE", RequestMethod.GET, Protocol.HTTP, Arrays.asList(types));
    }

    private static ScannerFindings input(String tool, Finding... findings) {
        List<Finding> list =
                findings.length == 0 ? Collections.emptyList() : Arrays.asList(findings);
        return new ScannerFindings(tool, list);
    }
}
