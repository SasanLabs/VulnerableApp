/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.benchmark.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.sasanlabs.benchmark.model.BenchmarkResult;
import org.sasanlabs.benchmark.model.DastGroundTruthEntry;
import org.sasanlabs.benchmark.model.DastVulnerability;
import org.sasanlabs.benchmark.model.Finding;
import org.sasanlabs.benchmark.model.ScannerFindings;
import org.sasanlabs.internal.utility.Protocol;
import org.sasanlabs.internal.utility.Variant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Scores one application's DAST findings. A finding is first looked up by endpoint, then matched
 * against the {@link ExpectedFinding}s of that endpoint.
 *
 * <p>The ground truth says whether each entry is HTTP or WebSocket. HTTP entries are keyed by URL
 * and request method; WebSocket entries are keyed by URL alone, because a WebSocket level is always
 * opened with a GET handshake and that method says nothing about which frames were tested.
 */
@Service
public class DastBenchmarkStrategy implements BenchmarkStrategy<DastGroundTruthEntry> {

    private static final Logger LOGGER = LogManager.getLogger(DastBenchmarkStrategy.class);

    private static final String METHOD_ANY = "ANY";

    private final String contextPath;

    public DastBenchmarkStrategy(@Value("${server.servlet.context-path:}") String contextPath) {
        this.contextPath = contextPath;
    }

    @Override
    public BenchmarkResult compare(ScannerFindings input, List<DastGroundTruthEntry> groundTruth) {
        Map<ExpectedFinding, Finding> expectedItems = new LinkedHashMap<>();
        Map<EndpointKey, List<ExpectedFinding>> expectedByEndpoint =
                groupByEndpoint(groundTruth, expectedItems);

        List<List<ExpectedFinding>> candidates = new ArrayList<>();
        List<Finding> unmatchedItems = new ArrayList<>();
        for (Finding finding : uniqueFindings(input)) {
            List<ExpectedFinding> matches = matchesOf(finding, expectedByEndpoint);
            if (matches.isEmpty()) {
                unmatchedItems.add(finding);
            } else {
                candidates.add(matches);
            }
        }
        Set<ExpectedFinding> credited = creditOnePerFinding(candidates);

        List<Finding> detectedItems = new ArrayList<>();
        List<Finding> missedItems = new ArrayList<>();
        expectedItems.forEach(
                (expected, item) ->
                        (credited.contains(expected) ? detectedItems : missedItems).add(item));

        int totalExpected = expectedItems.size();
        if (totalExpected == 0) {
            LOGGER.warn(
                    "Ground truth is empty; coverage cannot be computed and will be reported as"
                            + " 0.0");
        }
        return new BenchmarkResult(
                input.getTool(),
                totalExpected == 0 ? 0.0 : detectedItems.size() * 100.0 / totalExpected,
                totalExpected,
                detectedItems.size(),
                missedItems.size(),
                unmatchedItems.size(),
                detectedItems,
                missedItems,
                unmatchedItems);
    }

    /** The findings with a normalised URL, each listed once, without those that name no issue. */
    private List<Finding> uniqueFindings(ScannerFindings input) {
        List<Finding> unique = new ArrayList<>();
        if (input.getFindings() == null) {
            return unique;
        }
        Set<List<String>> seen = new HashSet<>();
        for (Finding finding : input.getFindings()) {
            if (finding == null || finding.getUrl() == null) {
                continue;
            }
            String url = normalizeUrl(finding.getUrl(), contextPath);
            String cwe = normalizeNumericId(finding.getCwe());
            String wasc = normalizeNumericId(finding.getWascId());
            String type = upperCaseOr(finding.getType(), "");
            if (cwe.isEmpty() && wasc.isEmpty() && type.isEmpty()) {
                continue;
            }
            if (seen.add(List.of(url, methodOf(finding.getMethod()), cwe, wasc, type))) {
                unique.add(
                        new Finding(
                                url,
                                finding.getType(),
                                null,
                                null,
                                finding.getCwe(),
                                finding.getWascId(),
                                finding.getMethod()));
            }
        }
        return unique;
    }

    /**
     * The vulnerabilities a finding can be, closest first. A finding does not say which protocol it
     * tested, so both the HTTP and the WebSocket endpoint at its URL are tried.
     */
    private static List<ExpectedFinding> matchesOf(
            Finding finding, Map<EndpointKey, List<ExpectedFinding>> expectedByEndpoint) {
        EndpointKey http = new EndpointKey(finding.getUrl(), methodOf(finding.getMethod()));
        EndpointKey webSocket = new EndpointKey(finding.getUrl(), null);
        return Stream.of(http, webSocket)
                .flatMap(key -> expectedByEndpoint.getOrDefault(key, List.of()).stream())
                .filter(expected -> expected.matches(finding))
                .sorted(
                        Comparator.comparingLong(
                                        (ExpectedFinding expected) -> expected.matchCount(finding))
                                .reversed())
                .toList();
    }

    /**
     * Credits each finding with at most one vulnerability, crediting as many as possible so the
     * score does not depend on the order of the findings.
     */
    private static Set<ExpectedFinding> creditOnePerFinding(
            List<List<ExpectedFinding>> candidates) {
        Map<ExpectedFinding, Integer> findingByExpected = new HashMap<>();
        for (int finding = 0; finding < candidates.size(); finding++) {
            credit(finding, candidates, findingByExpected, new HashSet<>());
        }
        return findingByExpected.keySet();
    }

    /**
     * Augmenting-path step: moves an earlier finding to another vulnerability if that frees one up.
     */
    private static boolean credit(
            int finding,
            List<List<ExpectedFinding>> candidates,
            Map<ExpectedFinding, Integer> findingByExpected,
            Set<ExpectedFinding> visited) {
        for (ExpectedFinding expected : candidates.get(finding)) {
            if (!visited.add(expected)) {
                continue;
            }
            Integer holder = findingByExpected.get(expected);
            if (holder == null || credit(holder, candidates, findingByExpected, visited)) {
                findingByExpected.put(expected, finding);
                return true;
            }
        }
        return false;
    }

    /**
     * Groups the expected vulnerabilities by endpoint and adds each, in order, to {@code
     * expectedItems} with the item it is reported as. HTTP vulnerabilities are also grouped under
     * {@link #METHOD_ANY}, for findings without a method.
     */
    private Map<EndpointKey, List<ExpectedFinding>> groupByEndpoint(
            List<DastGroundTruthEntry> groundTruth, Map<ExpectedFinding, Finding> expectedItems) {
        Map<EndpointKey, List<ExpectedFinding>> byEndpoint = new HashMap<>();
        Set<List<Object>> seen = new HashSet<>();
        for (DastGroundTruthEntry entry : groundTruth) {
            if (entry.getVariant() != Variant.UNSECURE || entry.getVulnerabilities() == null) {
                continue;
            }
            String url = normalizeUrl(entry.getUrl(), contextPath);
            // A null method marks a WebSocket row; HTTP rows without a method carry METHOD_ANY.
            String method =
                    Protocol.orDefault(entry.getProtocol())
                            .getMethodIfApplicable(methodOf(entry.getMethod()));
            EndpointKey endpoint = new EndpointKey(url, method);
            for (DastVulnerability vulnerability : entry.getVulnerabilities()) {
                List<Integer> cweIds = positiveIds(vulnerability.getCweIds());
                List<Integer> wascIds = positiveIds(vulnerability.getWascIds());
                String label = vulnerability.getLabel();
                label = label == null || label.isBlank() ? null : label.trim();
                ExpectedFinding expected = new ExpectedFinding(label, cweIds, wascIds);
                if (!expected.isMatchable()
                        || !seen.add(List.of(endpoint, upperCaseOr(label, ""), cweIds, wascIds))) {
                    continue;
                }
                expectedItems.put(expected, expected.toFinding(endpoint));
                byEndpoint.computeIfAbsent(endpoint, k -> new ArrayList<>()).add(expected);
                if (method != null && !METHOD_ANY.equals(method)) {
                    byEndpoint
                            .computeIfAbsent(
                                    new EndpointKey(url, METHOD_ANY), k -> new ArrayList<>())
                            .add(expected);
                }
            }
        }
        return byEndpoint;
    }

    private static String methodOf(String method) {
        return upperCaseOr(method, METHOD_ANY);
    }

    private static String upperCaseOr(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim().toUpperCase(Locale.ROOT);
    }

    private static List<Integer> positiveIds(List<Integer> ids) {
        if (ids == null) {
            return Collections.emptyList();
        }
        Set<Integer> filtered = new LinkedHashSet<>();
        for (Integer id : ids) {
            if (id != null && id > 0) {
                filtered.add(id);
            }
        }
        List<Integer> sorted = new ArrayList<>(filtered);
        Collections.sort(sorted);
        return sorted;
    }

    /**
     * Reduces a CWE/WASC string to its canonical digit form so {@code "CWE-89"}, {@code "cwe89"},
     * {@code "89"}, and zero-padded variants like {@code "CWE-089"} all hash the same. Returns the
     * empty string for {@code null} or all-non-digit input.
     */
    static String normalizeNumericId(String raw) {
        if (raw == null) {
            return "";
        }
        String digits = raw.replaceAll("\\D", "");
        if (digits.isEmpty()) {
            return "";
        }
        try {
            return Long.toString(Long.parseLong(digits));
        } catch (NumberFormatException nfe) {
            return digits;
        }
    }

    /**
     * Normalises a URL to a context-path-stripped path so absolute ground-truth URLs and relative
     * scanner-finding URLs compare equal.
     *
     * <p>Strips scheme + host + port, the context path the application is served under, the query
     * string, and a trailing slash. Leaves the path case unchanged. An empty or {@code null} {@code
     * contextPath} strips no prefix, leaving a root deployment's paths unchanged.
     */
    static String normalizeUrl(String url, String contextPath) {
        if (url == null) {
            return "";
        }
        String s = url.trim();
        int schemeIdx = s.indexOf("://");
        if (schemeIdx >= 0) {
            int pathIdx = s.indexOf('/', schemeIdx + 3);
            s = (pathIdx >= 0) ? s.substring(pathIdx) : "/";
        }
        int queryIdx = s.indexOf('?');
        if (queryIdx >= 0) {
            s = s.substring(0, queryIdx);
        }
        // for URLs like
        // /VulnerableApp/BlindSQLInjectionVulnerability/LEVEL_1;(SELECT%20*%20FROM%20(SELECT(SLEEP(5)))PpKC)%23"
        int zapSQLPayloadIdx = s.indexOf(';');
        if (zapSQLPayloadIdx >= 0) {
            s = s.substring(0, zapSQLPayloadIdx);
        }

        if (contextPath != null && !contextPath.isEmpty()) {
            if (s.equals(contextPath)) {
                s = "/";
            } else if (s.startsWith(contextPath + "/")) {
                s = s.substring(contextPath.length());
            }
        }
        if (s.length() > 1 && s.endsWith("/")) {
            s = s.substring(0, s.length() - 1);
        }
        if (s.isEmpty()) {
            return "/";
        }
        if (!s.startsWith("/")) {
            s = "/" + s;
        }
        return s;
    }
}
