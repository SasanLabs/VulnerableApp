/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.benchmark.service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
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
 * Scores DAST findings by URL, method, and CWE or WASC ID against each entry's {@code
 * vulnerabilities} objects.
 *
 * <p>The ground truth says whether each entry is HTTP or WebSocket. HTTP entries are keyed by URL
 * and request method; WebSocket entries are keyed by URL alone, because a WebSocket level is always
 * opened with a GET handshake and that method says nothing about which frames were tested.
 */
@Service
public class DastBenchmarkStrategy implements BenchmarkStrategy {

    private static final Logger LOGGER = LogManager.getLogger(DastBenchmarkStrategy.class);

    private static final String KEY_SEPARATOR = "::";
    private static final String AXIS_CWE = "CWE";
    private static final String AXIS_WASC = "WASC";
    private static final String METHOD_ANY = "ANY";
    private static final String CWE_PREFIX = "CWE-";

    private final BenchmarkGroundTruthProvider groundTruthProvider;
    private final String contextPath;

    public DastBenchmarkStrategy(
            BenchmarkGroundTruthProvider groundTruthProvider,
            @Value("${server.servlet.context-path:}") String contextPath) {
        this.groundTruthProvider = groundTruthProvider;
        this.contextPath = contextPath;
    }

    @Override
    public BenchmarkResult compare(ScannerFindings input) throws IOException {
        return ApplicationBenchmark.compare(
                input,
                groundTruthProvider.loadDast(),
                contextPath,
                DastGroundTruthEntry::getUrl,
                this::score);
    }

    private BenchmarkResult score(ScannerFindings input, List<DastGroundTruthEntry> groundTruth) {

        List<Finding> expectedRows = new ArrayList<>();
        Map<String, Set<Integer>> keyToExpected = buildExpectedIndex(groundTruth, expectedRows);

        List<List<Integer>> findingHits = new ArrayList<>();
        List<Finding> unmatchedItems = new ArrayList<>();
        Set<String> seenFindingSignatures = new HashSet<>();

        List<Finding> rawFindings =
                (input.getFindings() != null) ? input.getFindings() : new ArrayList<>();
        for (Finding finding : rawFindings) {
            if (finding == null || finding.getUrl() == null) {
                continue;
            }
            String url = normalizeUrl(finding.getUrl(), contextPath);
            String method =
                    (finding.getMethod() != null && !finding.getMethod().trim().isEmpty())
                            ? finding.getMethod().trim().toUpperCase(Locale.ROOT)
                            : METHOD_ANY;
            String cwe = normalizeNumericId(finding.getCwe());
            String wasc = normalizeNumericId(finding.getWascId());
            String type =
                    (finding.getType() != null && !finding.getType().trim().isEmpty())
                            ? finding.getType().trim().toUpperCase(Locale.ROOT)
                            : "";
            if (cwe.isEmpty() && wasc.isEmpty() && type.isEmpty()) {
                continue;
            }
            String signature = url + "|" + method + "|" + cwe + "|" + wasc + "|" + type;
            if (!seenFindingSignatures.add(signature)) {
                continue;
            }

            List<String> keys = keysForFinding(url, method, cwe, wasc);
            Set<Integer> hits = new LinkedHashSet<>();
            for (String key : keys) {
                Set<Integer> rows = keyToExpected.get(key);
                if (rows != null) {
                    hits.addAll(rows);
                }
            }
            if (hits.isEmpty()) {
                unmatchedItems.add(
                        new Finding(
                                url,
                                finding.getType(),
                                null,
                                null,
                                finding.getCwe(),
                                finding.getWascId(),
                                finding.getMethod()));
            } else {
                findingHits.add(new ArrayList<>(hits));
            }
        }
        Set<Integer> detectedIndices = creditOneObjectPerFinding(findingHits);

        List<Finding> detectedItems = new ArrayList<>();
        List<Finding> missedItems = new ArrayList<>();
        for (int i = 0; i < expectedRows.size(); i++) {
            if (detectedIndices.contains(i)) {
                detectedItems.add(expectedRows.get(i));
            } else {
                missedItems.add(expectedRows.get(i));
            }
        }

        int totalExpected = expectedRows.size();
        int detected = detectedIndices.size();
        double coverage;
        if (totalExpected == 0) {
            LOGGER.warn(
                    "Ground truth is empty; coverage cannot be computed and will be reported as"
                            + " 0.0");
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
     * Credits each finding with at most one expected object, crediting as many objects as possible
     * so the score does not depend on the order of the findings.
     */
    private static Set<Integer> creditOneObjectPerFinding(List<List<Integer>> findingHits) {
        Map<Integer, Integer> findingByObject = new HashMap<>();
        for (int finding = 0; finding < findingHits.size(); finding++) {
            credit(finding, findingHits, findingByObject, new HashSet<>());
        }
        return findingByObject.keySet();
    }

    /** Augmenting-path step: moves an earlier finding to another object if that frees one up. */
    private static boolean credit(
            int finding,
            List<List<Integer>> findingHits,
            Map<Integer, Integer> findingByObject,
            Set<Integer> visited) {
        for (Integer object : findingHits.get(finding)) {
            if (!visited.add(object)) {
                continue;
            }
            Integer holder = findingByObject.get(object);
            if (holder == null || credit(holder, findingHits, findingByObject, visited)) {
                findingByObject.put(object, finding);
                return true;
            }
        }
        return false;
    }

    private Map<String, Set<Integer>> buildExpectedIndex(
            List<DastGroundTruthEntry> groundTruth, List<Finding> rowsOut) {
        Map<String, Set<Integer>> keyToRows = new LinkedHashMap<>();
        Set<String> seenRowSignatures = new HashSet<>();
        for (DastGroundTruthEntry entry : groundTruth) {
            if (entry.getVariant() != Variant.UNSECURE) {
                continue;
            }
            String url = normalizeUrl(entry.getUrl(), contextPath);
            // A null method marks a WebSocket row; HTTP rows without a method carry METHOD_ANY.
            String rawMethod =
                    (entry.getMethod() != null && !entry.getMethod().trim().isEmpty())
                            ? entry.getMethod().trim().toUpperCase(Locale.ROOT)
                            : METHOD_ANY;
            String method =
                    Protocol.orDefault(entry.getProtocol()).getMethodIfApplicable(rawMethod);
            List<DastVulnerability> vulnerabilities = entry.getVulnerabilities();
            if (vulnerabilities == null || vulnerabilities.isEmpty()) {
                continue;
            }
            for (DastVulnerability vulnerability : vulnerabilities) {
                List<Integer> cweIds = positiveIds(vulnerability.getCweIds());
                List<Integer> wascIds = positiveIds(vulnerability.getWascIds());
                if (cweIds.isEmpty() && wascIds.isEmpty()) {
                    // No finding can match an object without IDs, so it is not expected.
                    continue;
                }
                String label =
                        (vulnerability.getLabel() != null
                                        && !vulnerability.getLabel().trim().isEmpty())
                                ? vulnerability.getLabel().trim()
                                : null;
                String normalizedLabel = label == null ? "" : label.toUpperCase(Locale.ROOT);
                String rowSignature =
                        keyPrefix(url, method)
                                + normalizedLabel
                                + KEY_SEPARATOR
                                + cweIds
                                + KEY_SEPARATOR
                                + wascIds;
                if (!seenRowSignatures.add(rowSignature)) {
                    continue;
                }
                String firstCwe = cweIds.isEmpty() ? null : CWE_PREFIX + cweIds.get(0);
                String firstWasc = wascIds.isEmpty() ? null : wascIds.get(0).toString();
                int rowIndex = rowsOut.size();
                rowsOut.add(new Finding(url, label, null, null, firstCwe, firstWasc, method));
                addExpectedAxisKeys(keyToRows, rowIndex, url, method, cweIds, wascIds);
                if (method != null) {
                    addExpectedAxisKeys(keyToRows, rowIndex, url, METHOD_ANY, cweIds, wascIds);
                }
            }
        }
        return keyToRows;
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

    private static void addExpectedAxisKeys(
            Map<String, Set<Integer>> keyToRows,
            int rowIndex,
            String url,
            String method,
            List<Integer> cweIds,
            List<Integer> wascIds) {
        for (Integer cweId : cweIds) {
            addKey(keyToRows, cweKey(url, method, cweId.toString()), rowIndex);
        }
        for (Integer wascId : wascIds) {
            addKey(keyToRows, wascKey(url, method, wascId.toString()), rowIndex);
        }
    }

    /**
     * Builds the finding's keys with its method, for HTTP entries, and with its URL alone, for
     * WebSocket entries. A finding does not say which protocol it tested, so both are tried.
     */
    private static List<String> keysForFinding(String url, String method, String cwe, String wasc) {
        if (cwe.isEmpty() && wasc.isEmpty()) {
            return Collections.emptyList();
        }
        List<String> keys = new ArrayList<>(4);
        for (String keyMethod : Arrays.asList(method, null)) {
            if (!cwe.isEmpty()) {
                keys.add(cweKey(url, keyMethod, cwe));
            }
            if (!wasc.isEmpty()) {
                keys.add(wascKey(url, keyMethod, wasc));
            }
        }
        return keys;
    }

    private static void addKey(Map<String, Set<Integer>> map, String key, int rowIndex) {
        map.computeIfAbsent(key, k -> new LinkedHashSet<>()).add(rowIndex);
    }

    /** Starts a key with the method when there is one, and with the URL alone otherwise. */
    private static String keyPrefix(String url, String method) {
        return (method != null ? method + KEY_SEPARATOR : "") + url + KEY_SEPARATOR;
    }

    private static String cweKey(String url, String method, String cweDigits) {
        return AXIS_CWE + KEY_SEPARATOR + keyPrefix(url, method) + cweDigits;
    }

    private static String wascKey(String url, String method, String wascDigits) {
        return AXIS_WASC + KEY_SEPARATOR + keyPrefix(url, method) + wascDigits;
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
