/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.benchmark.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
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

@ExtendWith(MockitoExtension.class)
class BenchmarkServiceTest {

    @Mock private BenchmarkGroundTruthProvider provider;

    private BenchmarkService service;

    @BeforeEach
    void setUp() {
        service =
                new BenchmarkService(
                        provider,
                        new ApplicationBenchmark(),
                        new DastBenchmarkStrategy(""),
                        new SastBenchmarkStrategy(),
                        "",
                        true,
                        "VulnerableApp");
    }

    @Test
    void dastScanType_usesDastGroundTruth() throws Exception {
        service.compare(new ScannerFindings("ZAP", ScanType.DAST, List.of()));

        verify(provider).loadDast();
        verify(provider, never()).loadSast();
    }

    @Test
    void sastScanType_usesSastGroundTruth() throws Exception {
        service.compare(new ScannerFindings("Semgrep", ScanType.SAST, List.of()));

        verify(provider).loadSast();
        verify(provider, never()).loadDast();
    }

    @Test
    void omittedScanType_defaultsToDast() throws Exception {
        service.compare(new ScannerFindings("ZAP", List.of()));

        verify(provider).loadDast();
        verify(provider, never()).loadSast();
    }

    @Test
    void totalsAddUpApplicationsAndUnattributedFindings() throws Exception {
        when(provider.loadSast())
                .thenReturn(
                        Map.of(
                                "one", List.of(issue("a.java")),
                                "two", List.of(issue("b.php"), issue("c.php"))));

        BenchmarkResult result =
                service.compare(
                        new ScannerFindings(
                                "Semgrep",
                                ScanType.SAST,
                                List.of(finding("a.java"), finding("unknown.py"))));

        assertThat(result.getTotalExpected()).isEqualTo(3);
        assertThat(result.getDetected()).isEqualTo(1);
        assertThat(result.getMissed()).isEqualTo(2);
        assertThat(result.getUnmatched()).isEqualTo(1);
        // The average of the two applications would be 50.
        assertThat(result.getCoverage()).isCloseTo(33.33, within(0.01));
        assertThat(result.getApplications().get("one").getCoverage()).isEqualTo(100.0);
        assertThat(result.getApplications().get("two").getCoverage()).isZero();
        assertThat(result.getUnmatchedItems().get(0).getApplication()).isNull();
    }

    private static ExpectedIssue issue(String file) {
        return new ExpectedIssue("CWE-89", "SQL", file, 10, 1);
    }

    private static Finding finding(String file) {
        return new Finding(null, "SQL", file, 10, "CWE-89");
    }
}
