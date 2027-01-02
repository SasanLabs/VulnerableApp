/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.benchmark.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.sasanlabs.benchmark.model.BenchmarkResult;
import org.sasanlabs.benchmark.model.DastGroundTruthEntry;
import org.sasanlabs.benchmark.model.ExpectedIssue;
import org.sasanlabs.benchmark.model.Finding;
import org.sasanlabs.benchmark.model.ScanType;
import org.sasanlabs.benchmark.model.ScannerFindings;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.ResourcePropertySource;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

class MergedGroundTruthTest {
    private static final String DAST_URL = "http://facade/scanner/dast";
    private static final String SAST_URL = "http://facade/scanner/sast";
    private static final String LOCAL_URL = "http://local/VulnerableApp/scanner/dast";
    private final RestTemplate rest = new RestTemplate();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(rest).build();
    private final ObjectMapper mapper = new ObjectMapper();
    private boolean multiApplication = true;

    @Test
    void dastReadsFacadeObjectAndScoresAllApplications() throws Exception {
        respond(
                DAST_URL,
                "{\"VulnerableApp\":"
                        + dastRows("/VulnerableApp/sql", "BLIND_SQL_INJECTION", 89, 19)
                        + ",\"VulnerableApp-jsp\":"
                        + dastRows("/VulnerableApp-jsp/xss", "REFLECTED_XSS", 79, 8)
                        + "}");
        BenchmarkResult result =
                dast(new Finding("/VulnerableApp-jsp/xss", null, null, null, "CWE-79"));
        assertThat(result.getTotalExpected()).isEqualTo(2);
        assertThat(result.getDetected()).isEqualTo(1);
        assertThat(result.getCoverage()).isEqualTo(50.0);
        assertThat(result.getApplications().get("VulnerableApp-jsp").getCoverage())
                .isEqualTo(100.0);
        assertThat(result.getApplications().get("VulnerableApp").getMissed()).isEqualTo(1);
        assertThat(result.getMissedItems())
                .extracting(Finding::getApplication)
                .containsExactly("VulnerableApp");
        server.verify();
    }

    @Test
    void dastMatchesForeignLabelsByIdsAndSeparatesSameLocationAcrossApps() throws Exception {
        respond(
                DAST_URL,
                "{\"alpha\":"
                        + dastRows("/same", "native-php-type", 943, 19)
                        + ",\"beta\":"
                        + dastRows("/same", "native-php-type", 943, 19)
                        + "}");
        BenchmarkResult result =
                dast(
                        new Finding("/same", "foreign-label", null, null, "CWE-943")
                                .withApplication("beta"));
        assertThat(result.getTotalExpected()).isEqualTo(2);
        assertThat(result.getDetected()).isEqualTo(1);
        assertThat(result.getApplications().get("alpha").getDetected()).isZero();
        assertThat(result.getApplications().get("beta").getDetected()).isEqualTo(1);
    }

    @Test
    void ambiguousDastFindingCannotCreditMultipleApplications() throws Exception {
        respond(
                DAST_URL,
                "{\"alpha\":"
                        + dastRows("/same", "BLIND_SQL_INJECTION", 89, 19)
                        + ",\"beta\":"
                        + dastRows("/same", "BLIND_SQL_INJECTION", 89, 19)
                        + "}");
        BenchmarkResult result = dast(new Finding("/same", null, null, null, "CWE-89"));
        assertThat(result.getDetected()).isZero();
        assertThat(result.getMissed()).isEqualTo(2);
        assertThat(result.getUnmatched()).isEqualTo(1);
        assertThat(result.getUnmatchedItems().get(0).getApplication()).isNull();
    }

    @Test
    void dastUnmatchedRouteIsAttributedByApplicationPrefix() throws Exception {
        respond(
                DAST_URL,
                "{\"VulnerableApp\":"
                        + dastRows("/VulnerableApp/sql", "BLIND_SQL_INJECTION", 89, 19)
                        + ",\"other\":[]}");
        BenchmarkResult result =
                dast(new Finding("/other/unknown?payload=test", null, null, null, "CWE-79"));
        assertThat(result.getApplications().get("other").getUnmatched()).isEqualTo(1);
        assertThat(result.getUnmatchedItems().get(0).getApplication()).isEqualTo("other");
    }

    @Test
    void dastFallbackFetchesLocalArrayAndKeepsOnlyLocalScope() throws Exception {
        server.expect(requestTo(DAST_URL))
                .andRespond(withException(new IOException("connection refused")));
        respond(LOCAL_URL, dastRows("/VulnerableApp/sql", "BLIND_SQL_INJECTION", 89, 19));
        BenchmarkResult result = dast(new Finding("/sql", null, null, null, "CWE-89"));
        assertThat(result.getApplications()).containsOnlyKeys("VulnerableApp");
        assertThat(result.getCoverage()).isEqualTo(100.0);
        server.verify();
    }

    @Test
    void unavailableFacadeAndLocalDastDoNotProduceMisleadingEmptySuccess() {
        server.expect(requestTo(DAST_URL)).andRespond(withServerError());
        server.expect(requestTo(LOCAL_URL)).andRespond(withServerError());
        assertThatThrownBy(() -> dast()).isInstanceOf(IOException.class);
        server.verify();
    }

    @Test
    void standaloneDastArrayMatchesNormalizedUrlAndCwe() throws Exception {
        multiApplication = false;
        respond(DAST_URL, dastRows("http://java/VulnerableApp/sql", "BLIND_SQL_INJECTION", 89, 19));
        BenchmarkResult result =
                dast(
                        new Finding(
                                "/sql?x=1", "scanner-specific", null, null, "CWE-089", null, "GET"),
                        new Finding("/missing", null, null, null, "CWE-89"));
        assertThat(result.getCoverage()).isEqualTo(100.0);
        assertThat(result.getApplications()).containsOnlyKeys("VulnerableApp");
        assertThat(result.getApplications().get("VulnerableApp").getUnmatched()).isEqualTo(1);
        server.verify();
    }

    @Test
    void sastScoresPerAppAndPreservesMissedAndUnmatchedLabels() throws Exception {
        respond(
                SAST_URL,
                "{\"java\":"
                        + sastRows("Java.java", 10)
                        + ",\"php\":"
                        + sastRows("index.php", 20)
                        + "}");
        BenchmarkResult result =
                sast(
                        sastFinding("./Java.java", 10),
                        sastFinding("other.php", 30).withApplication("php"));
        assertThat(result.getTotalExpected()).isEqualTo(2);
        assertThat(result.getCoverage()).isEqualTo(50.0);
        assertThat(result.getApplications().get("java").getDetected()).isEqualTo(1);
        assertThat(result.getApplications().get("php").getMissed()).isEqualTo(1);
        assertThat(result.getApplications().get("php").getUnmatched()).isEqualTo(1);
        assertThat(result.getMissedItems().get(0).getApplication()).isEqualTo("php");
        assertThat(result.getUnmatchedItems().get(0).getApplication()).isEqualTo("php");
        server.verify();
    }

    @Test
    void sameSastLocationRequiresApplicationToAvoidCrossAppCredit() throws Exception {
        respond(
                SAST_URL,
                "{\"one\":"
                        + sastRows("index.php", 20)
                        + ",\"two\":"
                        + sastRows("index.php", 20)
                        + "}");
        BenchmarkResult result =
                sast(
                        sastFinding("index.php", 20),
                        sastFinding("index.php", 20).withApplication("two"));
        assertThat(result.getDetected()).isEqualTo(1);
        assertThat(result.getUnmatched()).isEqualTo(1);
        assertThat(result.getApplications().get("one").getDetected()).isZero();
        assertThat(result.getApplications().get("two").getDetected()).isEqualTo(1);
    }

    @Test
    void duplicatesRemainSeparateAcrossApplications() throws Exception {
        respond(
                SAST_URL,
                "{\"one\":"
                        + sastRows("index.php", 20)
                        + ",\"two\":"
                        + sastRows("index.php", 20)
                        + "}");
        BenchmarkResult result =
                sast(
                        sastFinding("index.php", 20).withApplication("one"),
                        sastFinding("index.php", 20).withApplication("one"),
                        sastFinding("index.php", 20).withApplication("two"));
        assertThat(result.getDetected()).isEqualTo(2);
        assertThat(result.getCoverage()).isEqualTo(100.0);
    }

    @Test
    void unlabelledSastFindingInAFileOnlyOneAppHasStaysWithThatApp() throws Exception {
        respond(
                SAST_URL,
                "{\"one\":" + sastRows("a.php", 20) + ",\"two\":" + sastRows("b.php", 5) + "}");
        BenchmarkResult result = sast(sastFinding("a.php", 99));
        assertThat(result.getApplications().get("one").getUnmatched()).isEqualTo(1);
        assertThat(result.getUnmatchedItems().get(0).getApplication()).isEqualTo("one");
    }

    @Test
    void singleFacadeSastAppDoesNotClaimAnUnknownFile() throws Exception {
        respond(SAST_URL, "{\"other\":" + sastRows("known.java", 10) + "}");

        BenchmarkResult result =
                sast(sastFinding("known.java", 10), sastFinding("unknown.java", 10));

        assertThat(result.getApplications().get("other").getDetected()).isEqualTo(1);
        assertThat(result.getApplications().get("other").getUnmatched()).isZero();
        assertThat(result.getUnmatchedItems())
                .extracting(Finding::getFilePath, Finding::getApplication)
                .containsExactly(tuple("unknown.java", null));
        server.verify();
    }

    @Test
    void explicitUnknownApplicationCannotMatchKnownApp() throws Exception {
        respond(SAST_URL, "{\"one\":" + sastRows("index.php", 20) + "}");
        BenchmarkResult result = sast(sastFinding("index.php", 20).withApplication("unknown"));
        assertThat(result.getDetected()).isZero();
        assertThat(result.getApplications().get("unknown").getUnmatched()).isEqualTo(1);
    }

    @Test
    void sastFallsBackToConfiguredCsvProvider() throws Exception {
        server.expect(requestTo(SAST_URL)).andRespond(withServerError());
        BenchmarkResult result = sast(sastFinding("Local.java", 10));
        assertThat(result.getApplications()).containsOnlyKeys("VulnerableApp");
        assertThat(result.getDetected()).isEqualTo(1);
        server.verify();
    }

    @Test
    void invalidDastUrlFallsBackToLocalDast() throws Exception {
        respond(LOCAL_URL, dastRows("/VulnerableApp/sql", "BLIND_SQL_INJECTION", 89, 19));
        Map<String, List<DastGroundTruthEntry>> truth =
                withUrls(rest, "http://facade/{app}").loadDast();
        assertThat(truth).containsOnlyKeys("VulnerableApp");
        assertThat(truth.get("VulnerableApp"))
                .extracting(DastGroundTruthEntry::getUrl)
                .containsExactly("/VulnerableApp/sql");
        server.verify();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "facade/scanner/sast",
                "http://facade/{app}",
                "http:///scanner/sast",
                "http://facade:port/scanner/sast",
                "file:///scanner/sast"
            })
    void invalidSastUrlFallsBackToConfiguredCsvProvider(String url) throws Exception {
        assertThat(withUrls(new RestTemplate(), url).loadSast().get("VulnerableApp"))
                .extracting(ExpectedIssue::getFilePath)
                .containsExactly("Local.java");
    }

    @Test
    void sastFallsBackWhenTheFetchThrowsAnUncheckedException() throws Exception {
        server.expect(requestTo(SAST_URL))
                .andRespond(
                        request -> {
                            throw new RuntimeException("fetch failed");
                        });
        assertThat(provider().loadSast().get("VulnerableApp"))
                .extracting(ExpectedIssue::getFilePath)
                .containsExactly("Local.java");
        server.verify();
    }

    private static BenchmarkGroundTruthProvider withUrls(RestTemplate rest, String url) {
        return new BenchmarkGroundTruthProvider(
                rest,
                () ->
                        Collections.singletonList(
                                new ExpectedIssue("CWE-89", "SQL", "Local.java", 10, 1)),
                new ObjectMapper(),
                url,
                LOCAL_URL,
                url,
                true,
                "VulnerableApp");
    }

    @Test
    void standaloneSastHttpArrayIsSupported() throws Exception {
        multiApplication = false;
        respond(SAST_URL, sastRows("Local.java", 10));
        BenchmarkResult result =
                sast(sastFinding("Local.java", 10), sastFinding("unknown.java", 10));
        assertThat(result.getCoverage()).isEqualTo(100.0);
        assertThat(result.getApplications().get("VulnerableApp").getUnmatched()).isEqualTo(1);
        server.verify();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "null",
                "{}",
                "42",
                "{\"app\":[{\"filePath\":\"Java.java\",\"line\":10}]}",
                "{\"app\":[{\"filePath\":\"Java.java\",\"line\":10,\"type\":\" \",\"cwe\":\" \"}]}",
                "{\"app\":null}",
                "{\"app\":{}}",
                "{\"app\":[{}]}",
                "{\"app\":[{\"filePath\":\" \",\"line\":10,\"type\":\"SQL\"}]}",
                "{\"app\":[{\"filePath\":\"Java.java\",\"line\":0,\"type\":\"SQL\"}]}",
                "{\"app\":[{\"filePath\":\"Java.java\",\"line\":-1,\"type\":\"SQL\"}]}",
                "{\"app\":[{\"filePath\":\"Java.java\",\"line\":10,\"type\":\"SQL\",\"lineCount\":0}]}",
                "{\"app\":[{\"filePath\":\"Java.java\",\"line\":10,\"type\":\"SQL\",\"lineCount\":-1}]}",
                "{\"app\":[{\"filePath\":\"Java.java\",\"line\":10,\"type\":\"SQL\",\"lineCount\":3000000000}]}",
                "<html>unavailable</html>"
            })
    void malformedSastResponseFallsBackInsteadOfReportingEmptyCoverage(String body)
            throws Exception {
        respond(SAST_URL, body);
        BenchmarkResult result = sast(sastFinding("Local.java", 10));
        assertThat(result.getApplications()).containsOnlyKeys("VulnerableApp");
        assertThat(result.getDetected()).isEqualTo(1);
        server.verify();
    }

    @Test
    void facadeSastRowKeepsItsLineCount() throws Exception {
        respond(
                SAST_URL,
                "{\"java\":[{\"filePath\":\"Java.java\",\"line\":10,\"lineCount\":3,"
                        + "\"type\":\"SQL\",\"cwe\":\"CWE-89\"}]}");
        BenchmarkResult result = sast(sastFinding("Java.java", 12), sastFinding("Java.java", 13));
        assertThat(result.getDetected()).isEqualTo(1);
        assertThat(result.getUnmatchedItems()).extracting(Finding::getLine).containsExactly(13);
        assertThat(result.getApplications()).containsOnlyKeys("java");
        server.verify();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", ",\"lineCount\":null", ",\"lineCount\":1"})
    void facadeSastRowWithoutALongerLineCountMatchesOnlyItsLine(String lineCount) throws Exception {
        multiApplication = false;
        respond(
                SAST_URL,
                "[{\"filePath\":\"Java.java\",\"line\":10"
                        + lineCount
                        + ",\"type\":\"SQL\",\"cwe\":\"CWE-89\"}]");
        BenchmarkResult result = sast(sastFinding("Java.java", 10), sastFinding("Java.java", 11));
        assertThat(result.getDetected()).isEqualTo(1);
        assertThat(result.getUnmatchedItems()).extracting(Finding::getLine).containsExactly(11);
        assertThat(result.getApplications()).containsOnlyKeys("VulnerableApp");
        server.verify();
    }

    @Test
    void sastDetectedItemsAreListedPerApplicationAndInTheAggregate() throws Exception {
        respond(
                SAST_URL,
                "{\"java\":"
                        + sastRows("Java.java", 10)
                        + ",\"php\":"
                        + sastRows("index.php", 20)
                        + "}");
        BenchmarkResult sast = sast(sastFinding("Java.java", 10));
        assertThat(sast.getDetectedItems())
                .extracting(Finding::getApplication, Finding::getFilePath)
                .containsExactly(tuple("java", "Java.java"));
        assertThat(sast.getApplications().get("java").getDetectedItems()).hasSize(1);
        assertThat(sast.getApplications().get("php").getDetectedItems()).isEmpty();
        server.verify();
    }

    @Test
    void dastDetectedItemsAreListedPerApplicationAndInTheAggregate() throws Exception {
        respond(
                DAST_URL,
                "{\"VulnerableApp\":"
                        + dastRows("/VulnerableApp/sql", "BLIND_SQL_INJECTION", 89, 19)
                        + ",\"VulnerableApp-jsp\":"
                        + dastRows("/VulnerableApp-jsp/xss", "REFLECTED_XSS", 79, 8)
                        + "}");
        BenchmarkResult dast =
                dast(new Finding("/VulnerableApp-jsp/xss", null, null, null, "CWE-79"));
        assertThat(dast.getDetectedItems())
                .extracting(Finding::getApplication, Finding::getType)
                .containsExactly(tuple("VulnerableApp-jsp", "REFLECTED_XSS"));
        assertThat(dast.getApplications().get("VulnerableApp").getDetectedItems()).isEmpty();
        server.verify();
    }

    @Test
    void emptyApplicationsAreRetainedAndDoNotPreventOtherAppsScoring() throws Exception {
        respond(SAST_URL, "{\"empty\":[],\"java\":" + sastRows("Java.java", 10) + "}");
        BenchmarkResult result = sast(sastFinding("Java.java", 10));
        assertThat(result.getApplications().get("empty").getTotalExpected()).isZero();
        assertThat(result.getCoverage()).isEqualTo(100.0);
    }

    @Test
    void persistedSchemaRetainsPerAppMetricsAndInputApplication(@TempDir Path dir)
            throws Exception {
        respond(
                SAST_URL,
                "{\"java\":"
                        + sastRows("Java.java", 10)
                        + ",\"php\":"
                        + sastRows("index.php", 20)
                        + "}");
        ScannerFindings input =
                mapper.readValue(
                        "{\"tool\":\"Semgrep\",\"scanType\":\"SAST\",\"findings\":[{\"application\":\"java\",\"filePath\":\"Java.java\",\"line\":10,\"cwe\":\"CWE-89\"}]}",
                        ScannerFindings.class);
        BenchmarkResult result = benchmark(provider(), "/VulnerableApp").compare(input);
        Path target = new BenchmarkResultWriter(mapper, dir.toString()).write(result);
        JsonNode json = mapper.readTree(target.toFile());
        assertThat(json.path("schemaVersion").asInt()).isEqualTo(2);
        assertThat(json.has("groundTruthFallback")).isFalse();
        assertThat(json.at("/applications/java/detected").asInt()).isEqualTo(1);
        assertThat(json.at("/applications/php/missed").asInt()).isEqualTo(1);
        assertThat(json.at("/missedItems/0/application").asText()).isEqualTo("php");
        assertThat(json.at("/detectedItems/0/application").asText()).isEqualTo("java");
        BenchmarkResult roundTrip = mapper.readValue(target.toFile(), BenchmarkResult.class);
        assertThat(roundTrip.getApplications().get("java").getCoverage()).isEqualTo(100.0);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "{}",
                "{\"app\":[{}]}",
                "{\"app\":[{\"variant\":\"UNSECURE\",\"url\":\"/x\",\"vulnerabilities\":[]}]}",
                "{\"app\":[{\"variant\":\"UNSECURE\",\"url\":\"/x\",\"vulnerabilities\":[null]}]}"
            })
    void malformedDastRowsTriggerLocalFallback(String body) throws Exception {
        respond(DAST_URL, body);
        respond(LOCAL_URL, dastRows("/VulnerableApp/sql", "BLIND_SQL_INJECTION", 89, 19));
        BenchmarkResult result = dast(new Finding("/sql", null, null, null, "CWE-89"));
        assertThat(result.getApplications()).containsOnlyKeys("VulnerableApp");
        assertThat(result.getDetected()).isEqualTo(1);
        server.verify();
    }

    @Test
    void unmigratedAppOmittingVulnerabilitiesIsSkippedWithoutFallback() throws Exception {
        respond(
                DAST_URL,
                "{\"VulnerableApp\":"
                        + dastRows("/VulnerableApp/sql", "BLIND_SQL_INJECTION", 89, 19)
                        + ",\"VulnerableApp-php\":[{\"url\":\"/VulnerableApp-php/nosql\","
                        + "\"variant\":\"UNSECURE\",\"method\":\"POST\",\"protocol\":\"HTTP\","
                        + "\"vulnerabilityTypes\":[\"MongoDB NoSQL Injection\"],"
                        + "\"cweIds\":[943],\"wascIds\":[19]}]}");
        BenchmarkResult result =
                dast(new Finding("/VulnerableApp/sql", null, null, null, "CWE-89"));
        assertThat(result.getApplications()).containsOnlyKeys("VulnerableApp", "VulnerableApp-php");
        assertThat(result.getApplications().get("VulnerableApp").getDetected()).isEqualTo(1);
        assertThat(result.getApplications().get("VulnerableApp-php").getTotalExpected()).isZero();
        assertThat(result.getTotalExpected()).isEqualTo(1);
        assertThat(result.getCoverage()).isEqualTo(100.0);
        server.verify();
    }

    @Test
    void unlabeledVulnerabilityObjectMatchesByCwe() throws Exception {
        multiApplication = false;
        respond(
                DAST_URL,
                "[{\"url\":\"/VulnerableApp/path\",\"variant\":\"UNSECURE\","
                        + "\"method\":\"GET\",\"protocol\":\"HTTP\","
                        + "\"vulnerabilities\":[{\"cweIds\":[22],\"wascIds\":[]}]}]");
        BenchmarkResult result =
                dast(new Finding("/path", null, null, null, "CWE-22", null, "GET"));
        assertThat(result.getTotalExpected()).isEqualTo(1);
        assertThat(result.getDetected()).isEqualTo(1);
        assertThat(result.getDetectedItems().get(0).getType()).isNull();
        server.verify();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", ",\"vulnerabilities\":[]"})
    void secureDastRowWithoutVulnerabilitiesIsAccepted(String vulnerabilitiesField)
            throws Exception {
        respond(
                DAST_URL,
                "{\"VulnerableApp\":"
                        + dastRows("/VulnerableApp/sql", "BLIND_SQL_INJECTION", 89, 19)
                        + ",\"other\":[{\"url\":\"/other/safe\",\"variant\":\"SECURE\","
                        + "\"method\":\"GET\""
                        + vulnerabilitiesField
                        + "}]}");
        BenchmarkResult result =
                dast(new Finding("/VulnerableApp/sql", null, null, null, "CWE-89"));
        assertThat(result.getApplications()).containsOnlyKeys("VulnerableApp", "other");
        assertThat(result.getDetected()).isEqualTo(1);
        server.verify();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/shared", "/VulnerableApp/shared"})
    void secureRouteInAnotherAppKeepsUnlabelledFindingAmbiguous(String path) throws Exception {
        respond(
                DAST_URL,
                "{\"VulnerableApp\":"
                        + dastRows(path, "REFLECTED_XSS", 79, 8)
                        + ",\"other\":"
                        + dastRows(path, "REFLECTED_XSS", 79, 8).replace("UNSECURE", "SECURE")
                        + "}");
        BenchmarkResult result = dast(new Finding(path, null, null, null, "CWE-79"));
        assertThat(result.getTotalExpected()).isEqualTo(1);
        assertThat(result.getDetected()).isZero();
        assertThat(result.getUnmatched()).isEqualTo(1);
        assertThat(result.getUnmatchedItems().get(0).getApplication()).isNull();
        assertThat(result.getApplications().get("other").getTotalExpected()).isZero();
        server.verify();
    }

    @Test
    void explicitApplicationStillMatchesSharedRouteWithoutCreditingSecureApp() throws Exception {
        respond(
                DAST_URL,
                "{\"VulnerableApp\":"
                        + dastRows("/shared", "REFLECTED_XSS", 79, 8)
                        + ",\"other\":"
                        + dastRows("/shared", "REFLECTED_XSS", 79, 8).replace("UNSECURE", "SECURE")
                        + "}");
        BenchmarkResult result =
                dast(
                        new Finding("/shared", null, null, null, "CWE-79")
                                .withApplication("VulnerableApp"),
                        new Finding("/shared", null, null, null, "CWE-79")
                                .withApplication("other"));
        assertThat(result.getDetected()).isEqualTo(1);
        assertThat(result.getApplications().get("VulnerableApp").getCoverage()).isEqualTo(100.0);
        assertThat(result.getApplications().get("other").getDetected()).isZero();
        assertThat(result.getUnmatchedItems())
                .extracting(Finding::getApplication)
                .containsExactly("other");
        server.verify();
    }

    @Test
    void distinctFullRoutesAreNotConfusedByContextPathNormalization() throws Exception {
        respond(
                DAST_URL,
                "{\"VulnerableApp\":"
                        + dastRows("/VulnerableApp/shared", "REFLECTED_XSS", 79, 8)
                        + ",\"other\":"
                        + dastRows("/shared", "REFLECTED_XSS", 79, 8).replace("UNSECURE", "SECURE")
                        + "}");
        BenchmarkResult result =
                dast(
                        new Finding("/VulnerableApp/shared", null, null, null, "CWE-79"),
                        new Finding("/shared", null, null, null, "CWE-79"));
        assertThat(result.getDetected()).isEqualTo(1);
        assertThat(result.getUnmatched()).isEqualTo(1);
        assertThat(result.getApplications().get("VulnerableApp").getCoverage()).isEqualTo(100.0);
        assertThat(result.getUnmatchedItems().get(0).getApplication()).isNull();
        server.verify();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/VulnerableApp", "/custom"})
    void unknownRouteUnderAppContextCannotMatchAnotherAppsAlias(String context) throws Exception {
        respond(
                DAST_URL,
                "{\"VulnerableApp\":"
                        + dastRows(context + "/sql1", "REFLECTED_XSS", 79, 8)
                        + ",\"other\":"
                        + dastRows("/sql2", "REFLECTED_XSS", 79, 8)
                        + "}");
        BenchmarkResult result =
                benchmark(provider(), context)
                        .compare(
                                new ScannerFindings(
                                        "ZAP",
                                        Collections.singletonList(
                                                new Finding(
                                                        context + "/sql2",
                                                        null,
                                                        null,
                                                        null,
                                                        "CWE-79"))));
        assertThat(result.getDetected()).isZero();
        assertThat(result.getUnmatched()).isEqualTo(1);
        assertThat(result.getApplications().get("other").getDetected()).isZero();
        server.verify();
    }

    @Test
    void singleFacadeDastAppDoesNotClaimAnotherAppsContext() throws Exception {
        String body = "{\"other\":" + dastRows("/shared", "REFLECTED_XSS", 79, 8) + "}";
        respond(DAST_URL, body);
        respond(DAST_URL, body);

        BenchmarkResult outside =
                dast(new Finding("/VulnerableApp/shared", null, null, null, "CWE-79"));
        BenchmarkResult inside = dast(new Finding("/shared", null, null, null, "CWE-79"));

        assertThat(outside.getApplications()).containsOnlyKeys("other");
        assertThat(outside.getDetected()).isZero();
        assertThat(outside.getApplications().get("other").getMissed()).isEqualTo(1);
        assertThat(outside.getApplications().get("other").getUnmatched()).isZero();
        assertThat(outside.getUnmatchedItems())
                .extracting(Finding::getApplication)
                .containsExactly((String) null);
        assertThat(inside.getApplications().get("other").getDetected()).isEqualTo(1);
        server.verify();
    }

    @Test
    void blankDastUrlUsesLocalDastInsteadOfSastGroundTruth() throws Exception {
        respond(LOCAL_URL, dastRows("/VulnerableApp/sql", "BLIND_SQL_INJECTION", 89, 19));
        BenchmarkGroundTruthProvider blank =
                new BenchmarkGroundTruthProvider(
                        rest,
                        () -> {
                            throw new AssertionError("DAST must not load the SAST CSV");
                        },
                        mapper,
                        "",
                        LOCAL_URL,
                        SAST_URL,
                        true,
                        "VulnerableApp");
        BenchmarkResult result =
                benchmark(blank, "/VulnerableApp")
                        .compare(
                                new ScannerFindings(
                                        "ZAP",
                                        Collections.singletonList(
                                                new Finding("/sql", null, null, null, "CWE-89"))));
        assertThat(result.getDetected()).isEqualTo(1);
        server.verify();
    }

    @Test
    void facadeWebSocketRowCountsForItsApplicationAndMatchesOnUrl() throws Exception {
        respond(
                DAST_URL,
                "{\"VulnerableApp\":["
                        + "{\"url\":\"/VulnerableApp/xss\",\"variant\":\"UNSECURE\","
                        + "\"method\":\"GET\",\"protocol\":\"HTTP\","
                        + "\"vulnerabilities\":[{\"label\":\"REFLECTED_XSS\",\"cweIds\":[79],\"wascIds\":[8]}]},"
                        + "{\"url\":\"ws://localhost/VulnerableApp/ws/xss\",\"variant\":\"UNSECURE\","
                        + "\"method\":\"GET\",\"protocol\":\"WS\","
                        + "\"vulnerabilities\":[{\"label\":\"REFLECTED_XSS\",\"cweIds\":[79],\"wascIds\":[8]}]}],"
                        + "\"other\":"
                        + dastRows("/other/xss", "REFLECTED_XSS", 79, 8)
                        + "}");
        BenchmarkResult result =
                dast(
                        new Finding(
                                "/VulnerableApp/ws/xss", null, null, null, "CWE-79", null, "POST"));
        assertThat(result.getTotalExpected()).isEqualTo(3);
        assertThat(result.getDetected()).isEqualTo(1);
        assertThat(result.getApplications().get("VulnerableApp").getTotalExpected()).isEqualTo(2);
        assertThat(result.getApplications().get("VulnerableApp").getDetected()).isEqualTo(1);
        assertThat(result.getApplications().get("other").getDetected()).isZero();
        assertThat(result.getDetectedItems())
                .extracting(Finding::getApplication, Finding::getUrl, Finding::getMethod)
                .containsExactly(tuple("VulnerableApp", "/ws/xss", null));
        server.verify();
    }

    @Test
    void dastRowWithoutProtocolKeepsTheHttpMethodCheck() throws Exception {
        multiApplication = false;
        respond(DAST_URL, dastRows("/VulnerableApp/sql", "BLIND_SQL_INJECTION", 89, 19));
        BenchmarkResult result =
                dast(new Finding("/sql", null, null, null, "CWE-89", null, "POST"));
        assertThat(result.getDetected()).isZero();
        assertThat(result.getUnmatched()).isEqualTo(1);
        server.verify();
    }

    @ParameterizedTest
    @CsvSource({"GET, GET", "POST, "})
    void mixedProtocolsAtTheSameUrlStayWithinTheSelectedApplication(
            String method, String expectedMethod) throws Exception {
        String rows =
                "[{\"url\":\"/shared\",\"variant\":\"UNSECURE\","
                        + "\"method\":\"GET\",\"protocol\":\"HTTP\","
                        + "\"vulnerabilities\":[{\"label\":\"REFLECTED_XSS\",\"cweIds\":[79],\"wascIds\":[8]}]},"
                        + "{\"url\":\"/shared\",\"variant\":\"UNSECURE\","
                        + "\"method\":\"GET\",\"protocol\":\"WS\","
                        + "\"vulnerabilities\":[{\"label\":\"REFLECTED_XSS\",\"cweIds\":[79],\"wascIds\":[8]}]}]";
        respond(DAST_URL, "{\"alpha\":" + rows + ",\"beta\":" + rows + "}");
        Finding finding =
                new Finding("/shared", null, null, null, "CWE-79", null, method)
                        .withApplication("beta");

        BenchmarkResult result = dast(finding, finding);

        assertThat(result.getTotalExpected()).isEqualTo(4);
        assertThat(result.getDetected()).isEqualTo(1);
        assertThat(result.getUnmatched()).isZero();
        assertThat(result.getCoverage()).isEqualTo(25.0);
        assertThat(result.getApplications().get("alpha").getDetected()).isZero();
        assertThat(result.getApplications().get("alpha").getMissed()).isEqualTo(2);
        assertThat(result.getApplications().get("beta").getDetected()).isEqualTo(1);
        assertThat(result.getDetectedItems())
                .extracting(Finding::getApplication, Finding::getMethod)
                .containsExactly(tuple("beta", expectedMethod));
        assertThat(finding.getUrl()).isEqualTo("/shared");
        assertThat(finding.getMethod()).isEqualTo(method);
        server.verify();
    }

    @Test
    void webSocketFindingWithoutApplicationCannotCreditAnAmbiguousUrl() throws Exception {
        String rows =
                "[{\"url\":\"/shared\",\"variant\":\"UNSECURE\","
                        + "\"method\":\"GET\",\"protocol\":\"WS\","
                        + "\"vulnerabilities\":[{\"label\":\"REFLECTED_XSS\",\"cweIds\":[79],\"wascIds\":[8]}]}]";
        respond(DAST_URL, "{\"alpha\":" + rows + ",\"beta\":" + rows + "}");

        BenchmarkResult result = dast(new Finding("/shared", null, null, null, "CWE-79"));

        assertThat(result.getTotalExpected()).isEqualTo(2);
        assertThat(result.getDetected()).isZero();
        assertThat(result.getMissed()).isEqualTo(2);
        assertThat(result.getApplications().get("alpha").getDetected()).isZero();
        assertThat(result.getApplications().get("beta").getDetected()).isZero();
        assertThat(result.getUnmatchedItems())
                .extracting(Finding::getApplication, Finding::getUrl)
                .containsExactly(tuple(null, "/shared"));
        server.verify();
    }

    @Test
    void httpDastRowWithoutMethodMatchesOnlyFindingsWithoutMethod() throws Exception {
        multiApplication = false;
        String row =
                "[{\"url\":\"/VulnerableApp/xss\",\"variant\":\"UNSECURE\","
                        + "\"vulnerabilities\":[{\"label\":\"REFLECTED_XSS\",\"cweIds\":[79],\"wascIds\":[8]}]}]";
        respond(DAST_URL, row);
        respond(DAST_URL, row);
        BenchmarkResult withMethod =
                dast(new Finding("/xss", null, null, null, "CWE-79", null, "POST"));
        BenchmarkResult withoutMethod = dast(new Finding("/xss", null, null, null, "CWE-79"));
        assertThat(withMethod.getDetected()).isZero();
        assertThat(withMethod.getUnmatched()).isEqualTo(1);
        assertThat(withoutMethod.getDetectedItems())
                .extracting(Finding::getUrl, Finding::getMethod)
                .containsExactly(tuple("/xss", "ANY"));
        server.verify();
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"ws\"", "\"WEBSOCKET\"", "{}"})
    void unknownDastProtocolTriggersLocalFallback(String protocol) throws Exception {
        respond(
                DAST_URL,
                "{\"app\":[{\"url\":\"/x\",\"variant\":\"UNSECURE\",\"protocol\":"
                        + protocol
                        + ",\"vulnerabilities\":[{\"label\":\"REFLECTED_XSS\",\"cweIds\":[79],\"wascIds\":[8]}]}]}");
        respond(LOCAL_URL, dastRows("/VulnerableApp/sql", "BLIND_SQL_INJECTION", 89, 19));
        BenchmarkResult result = dast(new Finding("/sql", null, null, null, "CWE-89"));
        assertThat(result.getApplications()).containsOnlyKeys("VulnerableApp");
        assertThat(result.getDetected()).isEqualTo(1);
        server.verify();
    }

    @Test
    void nativeAppCweAndWascIdsMatchWithoutEnumMapping() throws Exception {
        String body =
                "{\"VulnerableApp-php\":[{\"url\":\"/VulnerableApp-php/nosql\",\"variant\":\"UNSECURE\","
                        + "\"method\":\"POST\",\"protocol\":\"HTTP\","
                        + "\"vulnerabilities\":[{\"label\":\"MongoDB NoSQL Injection\","
                        + "\"cweIds\":[943],\"wascIds\":[19]}]}]}";
        respond(DAST_URL, body);
        respond(DAST_URL, body);

        BenchmarkResult byCwe =
                dast(
                        new Finding(
                                "/VulnerableApp-php/nosql",
                                "NoSQL Injection",
                                null,
                                null,
                                "CWE-943",
                                null,
                                "POST"));
        BenchmarkResult byWasc =
                dast(
                        new Finding(
                                "/VulnerableApp-php/nosql",
                                "NoSQL Injection",
                                null,
                                null,
                                null,
                                "19",
                                "POST"));

        assertThat(byCwe.getDetected()).isEqualTo(1);
        assertThat(byCwe.getUnmatched()).isZero();
        assertThat(byWasc.getDetected()).isEqualTo(1);
        assertThat(byWasc.getUnmatched()).isZero();
        server.verify();
    }

    @Test
    void multiVulnerabilityRowScoresEachObjectIndependently() throws Exception {
        multiApplication = false;
        String body =
                "[{\"url\":\"/VulnerableApp/upload\",\"variant\":\"UNSECURE\","
                        + "\"method\":\"POST\",\"protocol\":\"HTTP\","
                        + "\"vulnerabilities\":["
                        + "{\"label\":\"UNRESTRICTED_FILE_UPLOAD\",\"cweIds\":[434],\"wascIds\":[]},"
                        + "{\"label\":\"PATH_TRAVERSAL\",\"cweIds\":[22],\"wascIds\":[33]}]}]";
        respond(DAST_URL, body);
        respond(DAST_URL, body);

        BenchmarkResult byPathCwe =
                dast(new Finding("/upload", "scanner-type", null, null, "CWE-22", null, "POST"));
        BenchmarkResult byPathWasc =
                dast(new Finding("/upload", "scanner-type", null, null, null, "33", "POST"));

        assertThat(byPathCwe.getDetectedItems())
                .extracting(Finding::getType)
                .containsExactly("PATH_TRAVERSAL");
        assertThat(byPathCwe.getMissedItems())
                .extracting(Finding::getType)
                .containsExactly("UNRESTRICTED_FILE_UPLOAD");
        assertThat(byPathWasc.getDetectedItems())
                .extracting(Finding::getType)
                .containsExactly("PATH_TRAVERSAL");
        assertThat(byPathWasc.getMissedItems())
                .extracting(Finding::getType)
                .containsExactly("UNRESTRICTED_FILE_UPLOAD");
        server.verify();
    }

    @Test
    void emptyCweAndWascArraysInVulnerabilityObjectDoNotMatch() throws Exception {
        multiApplication = false;
        String body =
                "[{\"url\":\"/VulnerableApp/xss\",\"variant\":\"UNSECURE\","
                        + "\"method\":\"GET\",\"protocol\":\"HTTP\","
                        + "\"vulnerabilities\":[{\"label\":\"REFLECTED_XSS\",\"cweIds\":[],\"wascIds\":[]}]}]";
        respond(DAST_URL, body);
        respond(DAST_URL, body);

        BenchmarkResult byCwe = dast(new Finding("/xss", null, null, null, "CWE-79", null, "GET"));
        BenchmarkResult byWasc = dast(new Finding("/xss", null, null, null, null, "8", "GET"));

        assertThat(byCwe.getDetected()).isZero();
        assertThat(byCwe.getUnmatched()).isEqualTo(1);
        assertThat(byWasc.getDetected()).isZero();
        assertThat(byWasc.getUnmatched()).isEqualTo(1);
        server.verify();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "{\"app\":[{\"url\":\"/x\",\"variant\":\"INVALID\",\"vulnerabilities\":[{\"label\":\"REFLECTED_XSS\",\"cweIds\":[79],\"wascIds\":[8]}]}]}",
                "{\"app\":[{\"url\":\"/x\",\"variant\":\"unsecure\",\"vulnerabilities\":[{\"label\":\"REFLECTED_XSS\",\"cweIds\":[79],\"wascIds\":[8]}]}]}",
                "{\"app\":[{\"url\":\"/x\",\"variant\":\"UNSECURE\",\"vulnerabilities\":[{\"label\":\"REFLECTED_XSS\",\"cweIds\":[null]}]}]}"
            })
    void malformedDastFieldsTriggerLocalFallback(String body) throws Exception {
        respond(DAST_URL, body);
        respond(LOCAL_URL, dastRows("/VulnerableApp/sql", "BLIND_SQL_INJECTION", 89, 19));
        Map<String, List<DastGroundTruthEntry>> truth = provider().loadDast();
        assertThat(truth).containsOnlyKeys("VulnerableApp");
        assertThat(truth.get("VulnerableApp"))
                .extracting(DastGroundTruthEntry::getUrl)
                .containsExactly("/VulnerableApp/sql");
        server.verify();
    }

    @Test
    void environmentVariablesOverrideBenchmarkGroundTruthUrls() throws Exception {
        StandardEnvironment env = new StandardEnvironment();
        env.getPropertySources()
                .addFirst(
                        new MapPropertySource(
                                "env",
                                Map.of(
                                        "BENCHMARK_DAST_GROUNDTRUTH_URL",
                                        "http://VulnerableApp-facade/scanner/dast",
                                        "BENCHMARK_SAST_GROUNDTRUTH_URL",
                                        "http://VulnerableApp-facade/scanner/sast")));
        env.getPropertySources()
                .addLast(
                        new ResourcePropertySource(
                                new ClassPathResource("application.properties")));

        assertThat(env.getProperty("benchmark.dast.ground-truth.url"))
                .isEqualTo("http://VulnerableApp-facade/scanner/dast");
        assertThat(env.getProperty("benchmark.sast.ground-truth.url"))
                .isEqualTo("http://VulnerableApp-facade/scanner/sast");
    }

    @Test
    void multiApplicationModeWithTheLocalDastUrlReadsItsArray() throws Exception {
        String rows = dastRows("/VulnerableApp/sql", "BLIND_SQL_INJECTION", 89, 19);
        respond(LOCAL_URL, rows);
        respond(LOCAL_URL, rows);

        assertThat(withUrls(rest, LOCAL_URL).loadDast()).containsOnlyKeys("VulnerableApp");
        server.verify();
    }

    @Test
    void facadeResponseInSingleApplicationModeFallsBackToTheLocalGroundTruth() throws Exception {
        multiApplication = false;
        respond(DAST_URL, "{\"VulnerableApp-php\":" + dastRows("/php", "XSS", 79, 8) + "}");
        respond(LOCAL_URL, dastRows("/VulnerableApp/sql", "BLIND_SQL_INJECTION", 89, 19));

        assertThat(provider().loadDast()).containsOnlyKeys("VulnerableApp");
        server.verify();
    }

    @Test
    void sharedRouteIsNotResolvedToOneApplication() {
        DastGroundTruthEntry row = new DastGroundTruthEntry("/shared", null, null, null, null);
        ApplicationResolver resolver =
                new DastApplicationResolver(
                        Map.of("one", List.of(row), "two", List.of(row)), "/VulnerableApp");

        assertThat(resolver.resolve(new Finding("/shared", "XSS"))).isEmpty();
        assertThat(resolver.resolve(new Finding("/two/unknown", "XSS"))).contains("two");
    }

    private BenchmarkGroundTruthProvider provider() {
        return new BenchmarkGroundTruthProvider(
                rest,
                () ->
                        Collections.singletonList(
                                new ExpectedIssue("CWE-89", "SQL", "Local.java", 10, 1)),
                mapper,
                DAST_URL,
                LOCAL_URL,
                SAST_URL,
                multiApplication,
                "VulnerableApp");
    }

    private BenchmarkService benchmark(BenchmarkGroundTruthProvider provider, String contextPath) {
        return new BenchmarkService(
                provider,
                new ApplicationBenchmark(),
                new DastBenchmarkStrategy(contextPath),
                new SastBenchmarkStrategy(),
                contextPath,
                multiApplication,
                "VulnerableApp");
    }

    private void respond(String url, String body) {
        server.expect(requestTo(url)).andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
    }

    private BenchmarkResult dast(Finding... findings) throws IOException {
        return benchmark(provider(), "/VulnerableApp")
                .compare(new ScannerFindings("ZAP", Arrays.asList(findings)));
    }

    private BenchmarkResult sast(Finding... findings) throws IOException {
        return benchmark(provider(), "/VulnerableApp")
                .compare(new ScannerFindings("Semgrep", ScanType.SAST, Arrays.asList(findings)));
    }

    private static Finding sastFinding(String file, int line) {
        return new Finding(null, "SQL", file, line, "CWE-89");
    }

    private static String dastRows(String url, String label, int cweId, int wascId) {
        return "[{\"url\":\""
                + url
                + "\",\"variant\":\"UNSECURE\",\"method\":\"GET\",\"vulnerabilities\":[{\"label\":\""
                + label
                + "\",\"cweIds\":["
                + cweId
                + "],\"wascIds\":["
                + wascId
                + "]}]}]";
    }

    private static String sastRows(String path, int line) {
        return "[{\"filePath\":\""
                + path
                + "\",\"line\":"
                + line
                + ",\"type\":\"SQL\",\"cwe\":\"CWE-89\",\"numberOfSources\":1}]";
    }
}
