/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.benchmark.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.sasanlabs.benchmark.model.BenchmarkResult;
import org.sasanlabs.benchmark.model.Finding;
import org.sasanlabs.benchmark.model.ScannerFindings;
import org.springframework.stereotype.Service;

/**
 * Splits findings by application and scores each application on its own, so identical locations in
 * two applications cannot match each other.
 */
@Service
public class ApplicationBenchmark {

    public <T> ApplicationBenchmarkResult compare(
            ScannerFindings findings,
            Map<String, List<T>> groundTruth,
            ApplicationResolver resolver,
            BenchmarkStrategy<T> strategy) {
        Map<String, List<Finding>> findingsByApplication = new LinkedHashMap<>();
        groundTruth.keySet().forEach(app -> findingsByApplication.put(app, new ArrayList<>()));
        List<Finding> unattributed = new ArrayList<>();
        if (findings.getFindings() != null) {
            for (Finding finding : findings.getFindings()) {
                if (finding == null) {
                    continue;
                }
                applicationOf(finding, resolver)
                        .map(
                                app ->
                                        findingsByApplication.computeIfAbsent(
                                                app, k -> new ArrayList<>()))
                        .orElse(unattributed)
                        .add(finding);
            }
        }

        Map<String, BenchmarkResult> results = new LinkedHashMap<>();
        findingsByApplication.forEach(
                (app, appFindings) -> {
                    BenchmarkResult result =
                            strategy.compare(
                                    withFindings(findings, appFindings),
                                    groundTruth.getOrDefault(app, List.of()));
                    result.getDetectedItems().replaceAll(f -> f.withApplication(app));
                    result.getMissedItems().replaceAll(f -> f.withApplication(app));
                    result.getUnmatchedItems().replaceAll(f -> f.withApplication(app));
                    results.put(app, result);
                });
        return new ApplicationBenchmarkResult(
                results, unmatched(withFindings(findings, unattributed), strategy));
    }

    /** A finding that names its application keeps it. */
    private static Optional<String> applicationOf(Finding finding, ApplicationResolver resolver) {
        String named = finding.getApplication();
        return named != null && !named.isBlank() ? Optional.of(named) : resolver.resolve(finding);
    }

    /** Scored against no rows, so these findings are de-duplicated like all others. */
    private static <T> List<Finding> unmatched(
            ScannerFindings unattributed, BenchmarkStrategy<T> strategy) {
        return unattributed.getFindings().isEmpty()
                ? List.of()
                : strategy.compare(unattributed, List.of()).getUnmatchedItems();
    }

    private static ScannerFindings withFindings(ScannerFindings input, List<Finding> findings) {
        return new ScannerFindings(input.getTool(), input.getScanType(), findings);
    }
}
