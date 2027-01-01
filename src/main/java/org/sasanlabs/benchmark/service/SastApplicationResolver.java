/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.benchmark.service;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.sasanlabs.benchmark.model.ExpectedIssue;
import org.sasanlabs.benchmark.model.Finding;

/** Resolves a SAST finding by a file path that only one application has. */
public class SastApplicationResolver implements ApplicationResolver {

    private final Map<String, Set<String>> applicationsByFile = new HashMap<>();

    public SastApplicationResolver(Map<String, List<ExpectedIssue>> groundTruth) {
        groundTruth.forEach(
                (app, rows) ->
                        rows.forEach(
                                row ->
                                        applicationsByFile
                                                .computeIfAbsent(
                                                        SastBenchmarkStrategy.normalizeFilePath(
                                                                row.getFilePath()),
                                                        k -> new HashSet<>())
                                                .add(app)));
    }

    @Override
    public Optional<String> resolve(Finding finding) {
        Set<String> owners =
                applicationsByFile.getOrDefault(
                        SastBenchmarkStrategy.normalizeFilePath(finding.getFilePath()), Set.of());
        return owners.size() == 1 ? Optional.of(owners.iterator().next()) : Optional.empty();
    }
}
