/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.benchmark.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.sasanlabs.benchmark.model.BenchmarkResult;
import org.sasanlabs.benchmark.model.ExpectedIssue;
import org.sasanlabs.benchmark.model.Finding;
import org.sasanlabs.benchmark.model.ScanType;
import org.sasanlabs.benchmark.model.ScannerFindings;
import org.springframework.web.client.RestTemplate;

@ExtendWith(MockitoExtension.class)
class SastBenchmarkStrategyTest {

    private static final String SQLI_FILE =
            "src/main/java/org/sasanlabs/service/vulnerability/sqlInjection/"
                    + "BlindSQLInjectionVulnerability.java";
    private static final String XSS_FILE =
            "src/main/java/org/sasanlabs/service/vulnerability/xss/reflected/"
                    + "XSSWithHtmlTagInjection.java";

    @Mock private IExpectedIssuesProvider provider;

    private BenchmarkService benchmark;

    @BeforeEach
    void setUp() {
        benchmark =
                new BenchmarkService(
                        new BenchmarkGroundTruthProvider(
                                new RestTemplate(),
                                provider,
                                new ObjectMapper(),
                                "http://local/scanner/dast",
                                "http://local/scanner/dast",
                                "",
                                false,
                                "VulnerableApp"),
                        new ApplicationBenchmark(),
                        new DastBenchmarkStrategy(""),
                        new SastBenchmarkStrategy(),
                        "",
                        false,
                        "VulnerableApp");
    }

    @Test
    void perfectMatch_yields100Coverage() throws Exception {
        when(provider.getExpectedIssues())
                .thenReturn(
                        Arrays.asList(
                                expected("CWE-89", "SQL Injection", SQLI_FILE, 56),
                                expected("CWE-79", "Reflected XSS", XSS_FILE, 45)));

        BenchmarkResult result =
                benchmark.compare(
                        sastInput(
                                "Semgrep",
                                sastFinding(SQLI_FILE, 56, "CWE-89", "SQL Injection"),
                                sastFinding(XSS_FILE, 45, "CWE-79", "Reflected XSS")));

        assertThat(result.getCoverage()).isEqualTo(100.0);
        assertThat(result.getTotalExpected()).isEqualTo(2);
        assertThat(result.getDetected()).isEqualTo(2);
        assertThat(result.getMissed()).isZero();
        assertThat(result.getUnmatched()).isZero();
    }

    @Test
    void mixedDetectedMissedAndUnmatched() throws Exception {
        when(provider.getExpectedIssues())
                .thenReturn(
                        Arrays.asList(
                                expected("CWE-89", "SQL Injection", SQLI_FILE, 56),
                                expected("CWE-79", "Reflected XSS", XSS_FILE, 45)));

        BenchmarkResult result =
                benchmark.compare(
                        sastInput(
                                "Semgrep",
                                sastFinding(SQLI_FILE, 56, "CWE-89", "SQL Injection"),
                                sastFinding("src/main/java/Imaginary.java", 1, "CWE-99", "X")));

        assertThat(result.getTotalExpected()).isEqualTo(2);
        assertThat(result.getDetected()).isEqualTo(1);
        assertThat(result.getMissed()).isEqualTo(1);
        assertThat(result.getUnmatched()).isEqualTo(1);
        assertThat(result.getUnmatchedItems())
                .extracting(Finding::getFilePath, Finding::getLine)
                .containsExactly(tuple("src/main/java/Imaginary.java", 1));
        assertThat(result.getDetectedItems())
                .extracting(Finding::getFilePath, Finding::getLine, Finding::getCwe)
                .containsExactly(tuple(SQLI_FILE, 56, "CWE-89"));
        assertThat(result.getMissedItems())
                .extracting(Finding::getFilePath, Finding::getLine)
                .containsExactly(tuple(XSS_FILE, 45));
    }

    @Test
    void cweOnlyFinding_matchesGroundTruth() throws Exception {
        when(provider.getExpectedIssues())
                .thenReturn(
                        Collections.singletonList(
                                expected("CWE-89", "SQL Injection", SQLI_FILE, 56)));

        BenchmarkResult result =
                benchmark.compare(sastInput("Semgrep", sastFinding(SQLI_FILE, 56, "CWE-89", null)));

        assertThat(result.getDetected()).isEqualTo(1);
        assertThat(result.getUnmatched()).isZero();
    }

    @Test
    void typeOnlyFindingCaseInsensitive_matchesGroundTruth() throws Exception {
        when(provider.getExpectedIssues())
                .thenReturn(
                        Collections.singletonList(
                                expected("CWE-89", "SQL Injection", SQLI_FILE, 56)));

        BenchmarkResult result =
                benchmark.compare(
                        sastInput("Semgrep", sastFinding(SQLI_FILE, 56, null, "sql injection")));

        assertThat(result.getDetected()).isEqualTo(1);
        assertThat(result.getUnmatched()).isZero();
    }

    @Test
    void blankCweFinding_fallsBackToItsType() throws Exception {
        when(provider.getExpectedIssues())
                .thenReturn(
                        Collections.singletonList(
                                expected("CWE-89", "SQL Injection", SQLI_FILE, 56)));

        BenchmarkResult result =
                benchmark.compare(
                        sastInput("Semgrep", sastFinding(SQLI_FILE, 56, "  ", "SQL Injection")));

        assertThat(result.getDetected()).isEqualTo(1);
        assertThat(result.getUnmatched()).isZero();
    }

    @Test
    void rowWithoutACwe_isMatchedByTheFindingsType() throws Exception {
        when(provider.getExpectedIssues())
                .thenReturn(
                        Collections.singletonList(expected("", "SQL Injection", SQLI_FILE, 56)));

        BenchmarkResult result =
                benchmark.compare(
                        sastInput(
                                "Semgrep", sastFinding(SQLI_FILE, 56, "CWE-89", "SQL Injection")));

        assertThat(result.getDetected()).isEqualTo(1);
        assertThat(result.getUnmatched()).isZero();
    }

    @Test
    void sameCweFindingWhoseTypeMatchesARowWithoutACwe_matchesInEitherOrder() throws Exception {
        when(provider.getExpectedIssues())
                .thenReturn(
                        Collections.singletonList(expected("", "SQL Injection", SQLI_FILE, 56)));
        Finding otherType = sastFinding(SQLI_FILE, 56, "CWE-89", "sqli-rule");
        Finding rowType = sastFinding(SQLI_FILE, 56, "CWE-89", "SQL Injection");

        BenchmarkResult rowTypeLast = benchmark.compare(sastInput("Semgrep", otherType, rowType));
        BenchmarkResult rowTypeFirst = benchmark.compare(sastInput("Semgrep", rowType, otherType));

        for (BenchmarkResult result : Arrays.asList(rowTypeLast, rowTypeFirst)) {
            assertThat(result.getDetected()).isEqualTo(1);
            assertThat(result.getUnmatched()).isZero();
        }
    }

    @Test
    void sameCweFindingsThatMatchNothing_areReportedOnceAsUnmatched() throws Exception {
        when(provider.getExpectedIssues()).thenReturn(Collections.emptyList());

        BenchmarkResult result =
                benchmark.compare(
                        sastInput(
                                "Semgrep",
                                sastFinding(SQLI_FILE, 56, "CWE-89", "sqli-rule"),
                                sastFinding(SQLI_FILE, 56, "CWE-89", "SQL Injection")));

        assertThat(result.getUnmatchedItems())
                .extracting(Finding::getType)
                .containsExactly("sqli-rule");
    }

    @Test
    void filePathNormalization_handlesBackslashesAndLeadingDotSlash() throws Exception {
        when(provider.getExpectedIssues())
                .thenReturn(
                        Collections.singletonList(
                                expected("CWE-89", "SQL Injection", SQLI_FILE, 56)));

        String windowsishPath = "./" + SQLI_FILE.replace('/', '\\');

        BenchmarkResult result =
                benchmark.compare(
                        sastInput(
                                "Semgrep",
                                sastFinding(windowsishPath, 56, "CWE-89", "SQL Injection")));

        assertThat(result.getDetected()).isEqualTo(1);
        assertThat(result.getUnmatched()).isZero();
    }

    @Test
    void duplicateFindings_areCountedOnce() throws Exception {
        when(provider.getExpectedIssues())
                .thenReturn(
                        Collections.singletonList(
                                expected("CWE-89", "SQL Injection", SQLI_FILE, 56)));

        BenchmarkResult result =
                benchmark.compare(
                        sastInput(
                                "Semgrep",
                                sastFinding(SQLI_FILE, 56, "CWE-89", "SQL Injection"),
                                sastFinding(SQLI_FILE, 56, "CWE-89", "SQL Injection")));

        assertThat(result.getDetected()).isEqualTo(1);
        assertThat(result.getUnmatched()).isZero();
    }

    @Test
    void detectedItems_alwaysMatchTheDetectedCount_whenExpectedIssuesRepeat() throws Exception {
        ExpectedIssue sqli = expected("CWE-89", "SQL Injection", SQLI_FILE, 56);
        Finding finding = sastFinding(SQLI_FILE, 56, "CWE-89", "SQL Injection");

        // The same instance listed twice is one expected issue.
        when(provider.getExpectedIssues()).thenReturn(Arrays.asList(sqli, sqli));
        BenchmarkResult sameInstance = benchmark.compare(sastInput("Semgrep", finding));

        assertThat(sameInstance.getDetected()).isEqualTo(1);
        assertThat(sameInstance.getDetectedItems()).hasSize(sameInstance.getDetected());

        // Two identical CSV rows are separate instances, so both are expected and detected.
        when(provider.getExpectedIssues())
                .thenReturn(
                        Arrays.asList(sqli, expected("CWE-89", "SQL Injection", SQLI_FILE, 56)));
        BenchmarkResult identicalRows = benchmark.compare(sastInput("Semgrep", finding));

        assertThat(identicalRows.getDetected()).isEqualTo(2);
        assertThat(identicalRows.getDetectedItems()).hasSize(identicalRows.getDetected());
    }

    @Test
    void duplicateFindingsWithDifferingOptionalFields_areCountedOnce() throws Exception {
        when(provider.getExpectedIssues()).thenReturn(Collections.emptyList());

        BenchmarkResult result =
                benchmark.compare(
                        sastInput(
                                "Semgrep",
                                sastFinding(SQLI_FILE, 56, "CWE-89", "SQL Injection"),
                                sastFinding(SQLI_FILE, 56, null, "SQL Injection")));

        assertThat(result.getUnmatched()).isEqualTo(1);
        assertThat(result.getUnmatchedItems()).hasSize(1);
    }

    @Test
    void duplicateFindingsWithDifferingOptionalFields_inverseOrder_areCountedOnce()
            throws Exception {
        when(provider.getExpectedIssues()).thenReturn(Collections.emptyList());

        BenchmarkResult result =
                benchmark.compare(
                        sastInput(
                                "Semgrep",
                                sastFinding(SQLI_FILE, 56, null, "SQL Injection"),
                                sastFinding(SQLI_FILE, 56, "CWE-89", "SQL Injection")));

        assertThat(result.getUnmatched()).isEqualTo(1);
        assertThat(result.getUnmatchedItems()).hasSize(1);
    }

    @Test
    void sameLineAndTypeWithDifferentCwes_keepsBothFindings() throws Exception {
        when(provider.getExpectedIssues())
                .thenReturn(
                        Collections.singletonList(
                                expected("CWE-79", "Reflected XSS", XSS_FILE, 45)));

        BenchmarkResult result =
                benchmark.compare(
                        sastInput(
                                "Semgrep",
                                sastFinding(XSS_FILE, 45, "CWE-89", "generic-rule"),
                                sastFinding(XSS_FILE, 45, "CWE-79", "generic-rule")));

        assertThat(result.getDetected()).isEqualTo(1);
        assertThat(result.getUnmatchedItems())
                .extracting(Finding::getCwe)
                .containsExactly("CWE-89");
    }

    @Test
    void sameLineAndCweWithDifferentTypes_isCountedOnce() throws Exception {
        when(provider.getExpectedIssues()).thenReturn(Collections.emptyList());

        BenchmarkResult result =
                benchmark.compare(
                        sastInput(
                                "Semgrep",
                                sastFinding(SQLI_FILE, 56, "CWE-89", "SQL Injection"),
                                sastFinding(SQLI_FILE, 56, "CWE-89", "sqli-rule")));

        assertThat(result.getUnmatched()).isEqualTo(1);
    }

    @Test
    void findingWithAndWithoutCwe_isCountedOnceInEitherOrder() throws Exception {
        when(provider.getExpectedIssues())
                .thenReturn(
                        Collections.singletonList(
                                expected("CWE-89", "SQL Injection", SQLI_FILE, 56)));
        Finding withCwe = sastFinding(SQLI_FILE, 56, "CWE-89", "SQL Injection");
        Finding withoutCwe = sastFinding(SQLI_FILE, 56, null, "SQL Injection");

        BenchmarkResult cweFirst = benchmark.compare(sastInput("Semgrep", withCwe, withoutCwe));
        BenchmarkResult cweLast = benchmark.compare(sastInput("Semgrep", withoutCwe, withCwe));

        for (BenchmarkResult result : Arrays.asList(cweFirst, cweLast)) {
            assertThat(result.getDetected()).isEqualTo(1);
            assertThat(result.getUnmatched()).isZero();
        }
    }

    @Test
    void findingWithADifferentCwe_getsNoCreditFromItsType() throws Exception {
        when(provider.getExpectedIssues())
                .thenReturn(
                        Collections.singletonList(
                                expected("CWE-77", "Command Injection", SQLI_FILE, 53)));

        BenchmarkResult result =
                benchmark.compare(
                        sastInput(
                                "Semgrep",
                                sastFinding(SQLI_FILE, 53, "CWE-78", "Command Injection")));

        assertThat(result.getDetected()).isZero();
        assertThat(result.getUnmatched()).isEqualTo(1);
    }

    @Test
    void typeOnlyCopyOfAFindingWithADifferentCwe_getsNoCreditInEitherOrder() throws Exception {
        when(provider.getExpectedIssues())
                .thenReturn(
                        Collections.singletonList(
                                expected("CWE-77", "Command Injection", SQLI_FILE, 53)));
        Finding withCwe = sastFinding(SQLI_FILE, 53, "CWE-78", "Command Injection");
        Finding withoutCwe = sastFinding(SQLI_FILE, 53, null, "Command Injection");

        BenchmarkResult cweFirst = benchmark.compare(sastInput("Semgrep", withCwe, withoutCwe));
        BenchmarkResult cweLast = benchmark.compare(sastInput("Semgrep", withoutCwe, withCwe));

        for (BenchmarkResult result : Arrays.asList(cweFirst, cweLast)) {
            assertThat(result.getDetected()).isZero();
            assertThat(result.getUnmatched()).isEqualTo(1);
        }
    }

    @Test
    void emptyExpected_allFindingsBecomeUnmatched() throws Exception {
        when(provider.getExpectedIssues()).thenReturn(Collections.emptyList());

        BenchmarkResult result =
                benchmark.compare(
                        sastInput(
                                "Semgrep", sastFinding(SQLI_FILE, 56, "CWE-89", "SQL Injection")));

        assertThat(result.getTotalExpected()).isZero();
        assertThat(result.getDetected()).isZero();
        assertThat(result.getMissed()).isZero();
        assertThat(result.getUnmatched()).isEqualTo(1);
        assertThat(result.getCoverage()).isEqualTo(0.0);
    }

    @Test
    void emptyFindings_allExpectedAreMissed() throws Exception {
        when(provider.getExpectedIssues())
                .thenReturn(
                        Arrays.asList(
                                expected("CWE-89", "SQL Injection", SQLI_FILE, 56),
                                expected("CWE-79", "Reflected XSS", XSS_FILE, 45)));

        BenchmarkResult result =
                benchmark.compare(
                        new ScannerFindings("Semgrep", ScanType.SAST, Collections.emptyList()));

        assertThat(result.getTotalExpected()).isEqualTo(2);
        assertThat(result.getDetected()).isZero();
        assertThat(result.getMissed()).isEqualTo(2);
        assertThat(result.getUnmatched()).isZero();
        assertThat(result.getMissedItems())
                .extracting(Finding::getFilePath, Finding::getLine, Finding::getCwe)
                .containsExactlyInAnyOrder(
                        tuple(SQLI_FILE, 56, "CWE-89"), tuple(XSS_FILE, 45, "CWE-79"));
    }

    @Test
    void lineCountOfOne_keepsTheExactLineMatch() throws Exception {
        when(provider.getExpectedIssues())
                .thenReturn(
                        Collections.singletonList(
                                expected("CWE-89", "SQL Injection", SQLI_FILE, 56, 1)));

        BenchmarkResult result =
                benchmark.compare(
                        sastInput(
                                "SpotBugs",
                                sastFinding(SQLI_FILE, 55, "CWE-89", "SQL Injection"),
                                sastFinding(SQLI_FILE, 57, "CWE-89", "SQL Injection")));

        assertThat(result.getDetected()).isZero();
        assertThat(result.getMissed()).isEqualTo(1);
        assertThat(result.getUnmatched()).isEqualTo(2);
    }

    @Test
    void findingOnAnyLineOfTheRange_matches() throws Exception {
        for (int line = 84; line <= 86; line++) {
            when(provider.getExpectedIssues())
                    .thenReturn(
                            Collections.singletonList(
                                    expected("CWE-89", "SQL Injection", SQLI_FILE, 84, 3)));

            BenchmarkResult result =
                    benchmark.compare(
                            sastInput(
                                    "SpotBugs",
                                    sastFinding(SQLI_FILE, line, "CWE-89", "SQL Injection")));

            assertThat(result.getDetected()).as("finding on line %d", line).isEqualTo(1);
            assertThat(result.getUnmatched()).as("finding on line %d", line).isZero();
        }
    }

    @Test
    void findingsJustOutsideTheRange_stayUnmatched() throws Exception {
        when(provider.getExpectedIssues())
                .thenReturn(
                        Collections.singletonList(
                                expected("CWE-89", "SQL Injection", SQLI_FILE, 84, 3)));

        BenchmarkResult result =
                benchmark.compare(
                        sastInput(
                                "SpotBugs",
                                sastFinding(SQLI_FILE, 83, "CWE-89", "SQL Injection"),
                                sastFinding(SQLI_FILE, 87, "CWE-89", "SQL Injection")));

        assertThat(result.getDetected()).isZero();
        assertThat(result.getMissed()).isEqualTo(1);
        assertThat(result.getUnmatchedItems()).extracting(Finding::getLine).containsExactly(83, 87);
    }

    @Test
    void findingInsideTheRange_stillNeedsTheCweOrTypeAndTheFile() throws Exception {
        when(provider.getExpectedIssues())
                .thenReturn(
                        Collections.singletonList(
                                expected("CWE-89", "SQL Injection", SQLI_FILE, 84, 3)));

        BenchmarkResult result =
                benchmark.compare(
                        sastInput(
                                "SpotBugs",
                                sastFinding(SQLI_FILE, 85, "CWE-79", "Reflected XSS"),
                                sastFinding(XSS_FILE, 85, "CWE-89", "SQL Injection")));

        assertThat(result.getDetected()).isZero();
        assertThat(result.getMissed()).isEqualTo(1);
        assertThat(result.getUnmatched()).isEqualTo(2);
    }

    @Test
    void severalFindingsInOneRange_detectTheRowOnceAndNoneIsUnmatched() throws Exception {
        when(provider.getExpectedIssues())
                .thenReturn(
                        Collections.singletonList(
                                expected("CWE-89", "SQL Injection", SQLI_FILE, 84, 3)));

        BenchmarkResult result =
                benchmark.compare(
                        sastInput(
                                "SpotBugs",
                                sastFinding(SQLI_FILE, 84, "CWE-89", "SQL Injection"),
                                sastFinding(SQLI_FILE, 86, "CWE-89", "SQL Injection")));

        assertThat(result.getTotalExpected()).isEqualTo(1);
        assertThat(result.getDetected()).isEqualTo(1);
        assertThat(result.getCoverage()).isEqualTo(100.0);
        assertThat(result.getUnmatched()).isZero();
    }

    @Test
    void findingCoveredByTwoRows_detectsBoth() throws Exception {
        when(provider.getExpectedIssues())
                .thenReturn(
                        Arrays.asList(
                                expected("CWE-89", "SQL Injection", SQLI_FILE, 84, 3),
                                expected("CWE-89", "SQL Injection", SQLI_FILE, 86, 2)));

        BenchmarkResult result =
                benchmark.compare(
                        sastInput(
                                "SpotBugs", sastFinding(SQLI_FILE, 86, "CWE-89", "SQL Injection")));

        assertThat(result.getDetected()).isEqualTo(2);
        assertThat(result.getMissed()).isZero();
        assertThat(result.getUnmatched()).isZero();
    }

    @Test
    void missedRowWithARange_isReportedAtItsFirstLine() throws Exception {
        when(provider.getExpectedIssues())
                .thenReturn(
                        Collections.singletonList(
                                expected("CWE-89", "SQL Injection", SQLI_FILE, 84, 3)));

        BenchmarkResult result =
                benchmark.compare(
                        new ScannerFindings("SpotBugs", ScanType.SAST, Collections.emptyList()));

        assertThat(result.getMissedItems())
                .extracting(Finding::getFilePath, Finding::getLine, Finding::getCwe)
                .containsExactly(tuple(SQLI_FILE, 84, "CWE-89"));
    }

    @Test
    void largeLineCount_isMatchedAsARangeWithoutOverflow() throws Exception {
        when(provider.getExpectedIssues())
                .thenReturn(
                        Collections.singletonList(
                                expected(
                                        "CWE-89",
                                        "SQL Injection",
                                        SQLI_FILE,
                                        84,
                                        Integer.MAX_VALUE)));

        BenchmarkResult result =
                benchmark.compare(
                        sastInput(
                                "SpotBugs",
                                sastFinding(SQLI_FILE, 83, "CWE-89", "SQL Injection"),
                                sastFinding(
                                        SQLI_FILE, Integer.MAX_VALUE, "CWE-89", "SQL Injection")));

        assertThat(result.getDetected()).isEqualTo(1);
        assertThat(result.getUnmatchedItems()).extracting(Finding::getLine).containsExactly(83);
    }

    @Test
    void filePathNormalization_unitCases() {
        assertThat(SastBenchmarkStrategy.normalizeFilePath("./src/main/java/Foo.java"))
                .isEqualTo("src/main/java/Foo.java");
        assertThat(SastBenchmarkStrategy.normalizeFilePath("src\\main\\java\\Foo.java"))
                .isEqualTo("src/main/java/Foo.java");
        assertThat(SastBenchmarkStrategy.normalizeFilePath("  ./src/main/Foo.java  "))
                .isEqualTo("src/main/Foo.java");
        assertThat(SastBenchmarkStrategy.normalizeFilePath(null)).isEqualTo("");
    }

    private static ExpectedIssue expected(String cwe, String type, String file, int line) {
        return new ExpectedIssue(cwe, type, file, line, 1);
    }

    private static ExpectedIssue expected(
            String cwe, String type, String file, int line, int lineCount) {
        return new ExpectedIssue(cwe, type, file, line, 1, lineCount);
    }

    private static Finding sastFinding(String file, int line, String cwe, String type) {
        return new Finding(null, type, file, line, cwe);
    }

    private static ScannerFindings sastInput(String tool, Finding... findings) {
        List<Finding> list = Arrays.asList(findings);
        return new ScannerFindings(tool, ScanType.SAST, list);
    }
}
