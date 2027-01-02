/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.benchmark.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.sasanlabs.benchmark.model.BenchmarkResult;
import org.sasanlabs.benchmark.model.ExpectedIssue;
import org.sasanlabs.benchmark.model.Finding;
import org.sasanlabs.benchmark.model.ScannerFindings;
import org.springframework.stereotype.Service;

/**
 * Compares scanner findings against SAST ground truth and produces coverage / missed / unmatched
 * metrics for one application.
 *
 * <p>A finding is first looked up by file, then matched against the rows of that file: its line
 * must be one of the row's lines, {@code line} to {@code line + lineCount - 1}, and its CWE must be
 * the row's. The type label (case-insensitive) is compared instead when the finding or the row has
 * no CWE. A finding inside the ranges of two rows detects both. Scanner findings are expected to
 * emit project-relative paths; backslashes and leading {@code ./} are normalised.
 */
@Service
public class SastBenchmarkStrategy implements BenchmarkStrategy<ExpectedIssue> {

    private static final Logger LOGGER = LogManager.getLogger(SastBenchmarkStrategy.class);

    @Override
    public BenchmarkResult compare(ScannerFindings input, List<ExpectedIssue> expected) {
        Map<String, List<ExpectedIssue>> expectedByFile = new HashMap<>();
        for (ExpectedIssue row : expected) {
            expectedByFile
                    .computeIfAbsent(normalizeFilePath(row.getFilePath()), k -> new ArrayList<>())
                    .add(row);
        }

        // Every finding is matched, so the result does not depend on their order. Repeated findings
        // form one group, which is listed once as unmatched when none of them matches a row.
        Map<FindingKey, Finding> firstFindingOfGroup = new LinkedHashMap<>();
        Set<FindingKey> matchedGroups = new HashSet<>();
        Set<ExpectedIssue> detectedSet = new HashSet<>();
        for (Finding finding : withoutRepeats(input.getFindings())) {
            FindingKey group = FindingKey.of(finding);
            firstFindingOfGroup.putIfAbsent(group, finding);
            for (ExpectedIssue row : expectedByFile.getOrDefault(group.filePath(), List.of())) {
                if (matches(row, finding)) {
                    detectedSet.add(row);
                    matchedGroups.add(group);
                }
            }
        }

        List<Finding> unmatchedItems = new ArrayList<>();
        firstFindingOfGroup.forEach(
                (group, finding) -> {
                    if (!matchedGroups.contains(group)) {
                        unmatchedItems.add(finding);
                    }
                });

        List<Finding> detectedItems = new ArrayList<>();
        List<Finding> missedItems = new ArrayList<>();
        Set<ExpectedIssue> listedAsDetected = new HashSet<>();
        for (ExpectedIssue ei : expected) {
            if (!detectedSet.contains(ei)) {
                missedItems.add(toFinding(ei));
            } else if (listedAsDetected.add(ei)) {
                // Listed once, as detected counts it once
                detectedItems.add(toFinding(ei));
            }
        }

        int totalExpected = expected.size();
        int detected = detectedSet.size();
        double coverage;
        if (totalExpected == 0) {
            LOGGER.warn(
                    "SAST ground truth is empty; coverage cannot be computed and will be reported"
                            + " as 0.0");
            coverage = 0.0;
        } else {
            coverage = detected * 100.0 / totalExpected;
        }

        return new BenchmarkResult(
                input.getTool(),
                coverage,
                totalExpected,
                detected,
                missedItems.size(),
                unmatchedItems.size(),
                detectedItems,
                missedItems,
                unmatchedItems);
    }

    /**
     * The findings that can be matched. A finding without a CWE repeats a finding with one that has
     * the same file, line and type, whichever of the two comes first, so it is left out.
     */
    private static List<Finding> withoutRepeats(List<Finding> findings) {
        if (findings == null) {
            return List.of();
        }
        List<Finding> usable =
                findings.stream()
                        .filter(f -> f != null && f.getFilePath() != null && f.getLine() != null)
                        .filter(f -> hasText(f.getCwe()) || hasText(f.getType()))
                        .toList();
        Set<FindingKey> typesWithACwe =
                usable.stream()
                        .filter(f -> hasText(f.getCwe()) && hasText(f.getType()))
                        .map(FindingKey::ofType)
                        .collect(Collectors.toSet());
        return usable.stream()
                .filter(f -> hasText(f.getCwe()) || !typesWithACwe.contains(FindingKey.ofType(f)))
                .toList();
    }

    private static boolean matches(ExpectedIssue row, Finding finding) {
        boolean sameIssue =
                hasText(row.getCwe()) && hasText(finding.getCwe())
                        ? normalize(row.getCwe()).equals(normalize(finding.getCwe()))
                        : hasText(finding.getType())
                                && normalize(row.getVulnerabilityType())
                                        .equals(normalize(finding.getType()));
        return sameIssue && covers(row, finding.getLine());
    }

    /**
     * Compared without building the range, so a large count needs no memory and cannot overflow.
     */
    private static boolean covers(ExpectedIssue row, int line) {
        return line >= row.getLine() && (long) line - row.getLine() < row.getLineCount();
    }

    private static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }

    private static String normalize(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.ROOT);
    }

    /** What makes two findings the same: their place, and their CWE or else their type. */
    private record FindingKey(String filePath, int line, String cwe, String type) {

        static FindingKey of(Finding f) {
            return hasText(f.getCwe())
                    ? new FindingKey(
                            normalizeFilePath(f.getFilePath()),
                            f.getLine(),
                            normalize(f.getCwe()),
                            null)
                    : ofType(f);
        }

        static FindingKey ofType(Finding f) {
            return new FindingKey(
                    normalizeFilePath(f.getFilePath()), f.getLine(), null, normalize(f.getType()));
        }
    }

    /**
     * Normalises a SAST file path to a project-relative form: backslashes → forward slashes,
     * leading {@code ./} stripped, surrounding whitespace trimmed. Scanner authors are expected to
     * emit project-root-relative paths; absolute paths or unexpected prefixes will not match.
     */
    static String normalizeFilePath(String path) {
        if (path == null) {
            return "";
        }
        String s = path.trim().replace('\\', '/');
        while (s.startsWith("./")) {
            s = s.substring(2);
        }
        return s;
    }

    private static Finding toFinding(ExpectedIssue ei) {
        return new Finding(
                null,
                ei.getVulnerabilityType(),
                normalizeFilePath(ei.getFilePath()),
                ei.getLine(),
                ei.getCwe());
    }
}
