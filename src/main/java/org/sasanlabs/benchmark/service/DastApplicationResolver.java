/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.benchmark.service;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.sasanlabs.benchmark.model.DastGroundTruthEntry;
import org.sasanlabs.benchmark.model.Finding;

/**
 * Resolves a DAST finding by a URL that only one application has, secure URLs included, and then by
 * the application's name at the start of the path.
 */
public class DastApplicationResolver implements ApplicationResolver {

    private final Set<String> applications;
    private final String contextPath;
    private final Map<String, Set<String>> applicationsByFullPath = new HashMap<>();
    private final Map<String, Set<String>> applicationsByPath = new HashMap<>();

    public DastApplicationResolver(
            Map<String, List<DastGroundTruthEntry>> groundTruth, String contextPath) {
        this.applications = groundTruth.keySet();
        this.contextPath = contextPath == null ? "" : contextPath;
        groundTruth.forEach(
                (app, rows) ->
                        rows.forEach(
                                row -> {
                                    add(applicationsByFullPath, fullPath(row.getUrl()), app);
                                    add(applicationsByPath, path(row.getUrl()), app);
                                }));
    }

    @Override
    public Optional<String> resolve(Finding finding) {
        String fullPath = fullPath(finding.getUrl());
        Optional<String> named =
                applications.stream()
                        .filter(app -> isUnder(fullPath, "/" + app))
                        .max(Comparator.comparingInt(String::length));
        // A path that starts with an application's name or the context path is complete, so it is
        // not compared with the shortened paths of other applications.
        if (named.isPresent() || (!contextPath.isEmpty() && isUnder(fullPath, contextPath))) {
            Set<String> owners = applicationsByFullPath.get(fullPath);
            return owners == null ? named : onlyOne(owners);
        }
        return onlyOne(applicationsByPath.getOrDefault(path(finding.getUrl()), Set.of()));
    }

    private static boolean isUnder(String path, String prefix) {
        return path.equals(prefix) || path.startsWith(prefix + "/");
    }

    private static Optional<String> onlyOne(Set<String> owners) {
        return owners.size() == 1 ? Optional.of(owners.iterator().next()) : Optional.empty();
    }

    private static void add(Map<String, Set<String>> owners, String path, String app) {
        owners.computeIfAbsent(path, k -> new HashSet<>()).add(app);
    }

    private static String fullPath(String url) {
        return DastBenchmarkStrategy.normalizeUrl(url, "");
    }

    private String path(String url) {
        return DastBenchmarkStrategy.normalizeUrl(url, contextPath);
    }
}
