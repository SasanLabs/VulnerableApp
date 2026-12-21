/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.benchmark.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;
import org.sasanlabs.benchmark.model.BenchmarkResult;
import org.sasanlabs.benchmark.model.Finding;
import org.sasanlabs.benchmark.model.ScanType;
import org.sasanlabs.benchmark.model.ScannerFindings;

/**
 * Partitions findings before scoring so identical locations in separate apps cannot cross-match.
 */
final class ApplicationBenchmark {
    private ApplicationBenchmark() {}

    /**
     * Scores each application's findings against that application's rows. {@code rowLocation} gives
     * the file path or URL that marks a row as owned by its application.
     */
    static <T> BenchmarkResult compare(
            ScannerFindings input,
            BenchmarkGroundTruthProvider.GroundTruth<T> truth,
            String contextPath,
            Function<T, String> rowLocation,
            BiFunction<ScannerFindings, List<T>, BenchmarkResult> scorer) {
        Map<String, List<Finding>> grouped = new LinkedHashMap<>();
        truth.applications.keySet().forEach(app -> grouped.put(app, new ArrayList<>()));
        Map<String, Set<String>> owners = new LinkedHashMap<>();
        Map<String, Set<String>> fullUrlOwners = new LinkedHashMap<>();
        for (Map.Entry<String, List<T>> app : truth.applications.entrySet()) {
            for (T row : app.getValue()) {
                String rawLocation = rowLocation.apply(row);
                if (input.getScanType() == ScanType.SAST) {
                    String key = SastBenchmarkStrategy.normalizeFilePath(rawLocation);
                    owners.computeIfAbsent(key, ignored -> new LinkedHashSet<>()).add(app.getKey());
                } else {
                    String fullPath = DastBenchmarkStrategy.normalizeUrl(rawLocation, "");
                    fullUrlOwners
                            .computeIfAbsent(fullPath, ignored -> new LinkedHashSet<>())
                            .add(app.getKey());
                    String key = DastBenchmarkStrategy.normalizeUrl(rawLocation, contextPath);
                    owners.computeIfAbsent(key, ignored -> new LinkedHashSet<>()).add(app.getKey());
                }
            }
        }
        List<Finding> unattributed = new ArrayList<>();
        if (input.getFindings() != null) {
            for (Finding finding : input.getFindings()) {
                if (finding == null) {
                    continue;
                }
                String app =
                        resolveApplication(
                                finding,
                                input.getScanType(),
                                truth,
                                contextPath,
                                owners,
                                fullUrlOwners);
                if (app == null) {
                    unattributed.add(finding.withApplication(null));
                } else {
                    grouped.computeIfAbsent(app, key -> new ArrayList<>())
                            .add(finding.withApplication(app));
                }
            }
        }
        Map<String, BenchmarkResult> results = new LinkedHashMap<>();
        List<Finding> detectedItems = new ArrayList<>();
        List<Finding> missed = new ArrayList<>();
        List<Finding> unmatched = new ArrayList<>();
        int total = 0;
        int detected = 0;
        for (Map.Entry<String, List<Finding>> app : grouped.entrySet()) {
            BenchmarkResult result =
                    scorer.apply(
                            new ScannerFindings(
                                    input.getTool(), input.getScanType(), app.getValue()),
                            truth.applications.getOrDefault(app.getKey(), Collections.emptyList()));
            if (result.getDetectedItems() != null) {
                result.getDetectedItems().replaceAll(f -> f.withApplication(app.getKey()));
                detectedItems.addAll(result.getDetectedItems());
            }
            result.getMissedItems().replaceAll(f -> f.withApplication(app.getKey()));
            result.getUnmatchedItems().replaceAll(f -> f.withApplication(app.getKey()));
            results.put(app.getKey(), result);
            total += result.getTotalExpected();
            detected += result.getDetected();
            missed.addAll(result.getMissedItems());
            unmatched.addAll(result.getUnmatchedItems());
        }
        if (!unattributed.isEmpty()) {
            BenchmarkResult unknown =
                    scorer.apply(
                            new ScannerFindings(input.getTool(), input.getScanType(), unattributed),
                            Collections.emptyList());
            unmatched.addAll(unknown.getUnmatchedItems());
        }
        BenchmarkResult result =
                new BenchmarkResult(
                        input.getTool(),
                        total == 0 ? 0.0 : detected * 100.0 / total,
                        total,
                        detected,
                        missed.size(),
                        unmatched.size(),
                        detectedItems,
                        missed,
                        unmatched);
        result.setApplications(results);
        return result;
    }

    private static String resolveApplication(
            Finding finding,
            ScanType type,
            BenchmarkGroundTruthProvider.GroundTruth<?> truth,
            String contextPath,
            Map<String, Set<String>> owners,
            Map<String, Set<String>> fullUrlOwners) {
        if (finding.getApplication() != null && !finding.getApplication().isBlank()) {
            return finding.getApplication();
        }
        if (truth.standaloneApplication != null) {
            return truth.standaloneApplication;
        }
        String prefixOwner = null;
        if (type == ScanType.DAST && finding.getUrl() != null) {
            String path = DastBenchmarkStrategy.normalizeUrl(finding.getUrl(), "");
            for (String app : truth.applications.keySet()) {
                if ((path.equals("/" + app) || path.startsWith("/" + app + "/"))
                        && (prefixOwner == null || app.length() > prefixOwner.length())) {
                    prefixOwner = app;
                }
            }
            Set<String> fullOwners = fullUrlOwners.get(path);
            boolean explicitContext =
                    contextPath != null
                            && !contextPath.isEmpty()
                            && (path.equals(contextPath) || path.startsWith(contextPath + "/"));
            if (fullOwners != null && (prefixOwner != null || explicitContext)) {
                return fullOwners.size() == 1 ? fullOwners.iterator().next() : null;
            }
            if (prefixOwner != null || explicitContext) {
                return prefixOwner;
            }
        }
        Set<String> candidates = owners.get(location(finding, type, contextPath));
        if (candidates != null) {
            return candidates.size() == 1 ? candidates.iterator().next() : null;
        }
        return prefixOwner;
    }

    private static String location(Finding finding, ScanType type, String contextPath) {
        return type == ScanType.SAST
                ? SastBenchmarkStrategy.normalizeFilePath(finding.getFilePath())
                : DastBenchmarkStrategy.normalizeUrl(finding.getUrl(), contextPath);
    }
}
