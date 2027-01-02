/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.benchmark.service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.sasanlabs.benchmark.model.BenchmarkResult;
import org.sasanlabs.benchmark.model.DastGroundTruthEntry;
import org.sasanlabs.benchmark.model.ExpectedIssue;
import org.sasanlabs.benchmark.model.Finding;
import org.sasanlabs.benchmark.model.ScanType;
import org.sasanlabs.benchmark.model.ScannerFindings;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Entry point for the scanner-benchmark API. Loads the ground truth for the request's {@link
 * ScanType}, scores each application and adds the results up.
 */
@Service
public class BenchmarkService {

    private final BenchmarkGroundTruthProvider groundTruthProvider;
    private final ApplicationBenchmark applicationBenchmark;
    private final DastBenchmarkStrategy dastStrategy;
    private final SastBenchmarkStrategy sastStrategy;
    private final String contextPath;
    private final boolean multiApplication;
    private final String applicationName;

    public BenchmarkService(
            BenchmarkGroundTruthProvider groundTruthProvider,
            ApplicationBenchmark applicationBenchmark,
            DastBenchmarkStrategy dastStrategy,
            SastBenchmarkStrategy sastStrategy,
            @Value("${server.servlet.context-path:}") String contextPath,
            @Value("${benchmark.multi-application:false}") boolean multiApplication,
            @Value("${benchmark.application-name:VulnerableApp}") String applicationName) {
        this.groundTruthProvider = groundTruthProvider;
        this.applicationBenchmark = applicationBenchmark;
        this.dastStrategy = dastStrategy;
        this.sastStrategy = sastStrategy;
        this.contextPath = contextPath;
        this.multiApplication = multiApplication;
        this.applicationName = applicationName;
    }

    public BenchmarkResult compare(ScannerFindings input) throws IOException {
        ScanType scanType = input.getScanType() != null ? input.getScanType() : ScanType.DAST;
        return switch (scanType) {
            case DAST -> {
                Map<String, List<DastGroundTruthEntry>> truth = groundTruthProvider.loadDast();
                yield compare(
                        input,
                        truth,
                        new DastApplicationResolver(truth, contextPath),
                        dastStrategy);
            }
            case SAST -> {
                Map<String, List<ExpectedIssue>> truth = groundTruthProvider.loadSast();
                yield compare(input, truth, new SastApplicationResolver(truth), sastStrategy);
            }
            default -> throw new IllegalArgumentException("Unsupported scan type: " + scanType);
        };
    }

    private <T> BenchmarkResult compare(
            ScannerFindings input,
            Map<String, List<T>> groundTruth,
            ApplicationResolver multiApplicationResolver,
            BenchmarkStrategy<T> strategy) {
        ApplicationResolver resolver =
                multiApplication
                        ? multiApplicationResolver
                        : finding -> Optional.of(applicationName);
        return aggregate(
                input.getTool(),
                applicationBenchmark.compare(input, groundTruth, resolver, strategy));
    }

    /** Coverage comes from the summed counts, not from an average of the applications' coverage. */
    private static BenchmarkResult aggregate(String tool, ApplicationBenchmarkResult results) {
        int expected = 0;
        int detected = 0;
        List<Finding> detectedItems = new ArrayList<>();
        List<Finding> missedItems = new ArrayList<>();
        List<Finding> unmatchedItems = new ArrayList<>();
        for (BenchmarkResult result : results.applications().values()) {
            expected += result.getTotalExpected();
            detected += result.getDetected();
            detectedItems.addAll(result.getDetectedItems());
            missedItems.addAll(result.getMissedItems());
            unmatchedItems.addAll(result.getUnmatchedItems());
        }
        unmatchedItems.addAll(results.unattributed());
        BenchmarkResult total =
                new BenchmarkResult(
                        tool,
                        expected == 0 ? 0.0 : detected * 100.0 / expected,
                        expected,
                        detected,
                        missedItems.size(),
                        unmatchedItems.size(),
                        detectedItems,
                        missedItems,
                        unmatchedItems);
        total.setApplications(results.applications());
        return total;
    }
}
