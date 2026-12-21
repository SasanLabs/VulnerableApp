/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.benchmark.service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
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
import org.sasanlabs.benchmark.model.Finding;
import org.sasanlabs.benchmark.model.ScannerFindings;
import org.sasanlabs.internal.utility.Protocol;
import org.sasanlabs.internal.utility.Variant;
import org.sasanlabs.vulnerability.types.VulnerabilityType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Scores DAST findings by URL, method, and any matching type, CWE, or WASC axis.
 *
 * <p>The ground truth says whether each entry is HTTP or WebSocket. HTTP entries are keyed by URL
 * and request method; WebSocket entries are keyed by URL alone, because a WebSocket level is always
 * opened with a GET handshake and that method says nothing about which frames were tested.
 */
@Service
public class DastBenchmarkStrategy implements BenchmarkStrategy {

    private static final Logger LOGGER = LogManager.getLogger(DastBenchmarkStrategy.class);

    private static final String KEY_SEPARATOR = "::";
    private static final String AXIS_TYPE = "TYPE";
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

        Set<Integer> detectedIndices = new LinkedHashSet<>();
        List<Finding> unmatchedItems = new ArrayList<>();
        Set<String> seenFindingSignatures = new HashSet<>();

        List<Finding> rawFindings =
                (input.getFindings() != null) ? input.getFindings() : new ArrayList<>();
        for (Finding finding : rawFindings) {
            if (finding == null || finding.getUrl() == null) {
                continue;
            }
            String url = normalizeUrl(finding.getUrl(), contextPath);
            List<String> keys = keysForFinding(url, finding);
            if (keys.isEmpty()) {
                continue;
            }
            String signature = String.join("|", keys);
            if (!seenFindingSignatures.add(signature)) {
                continue;
            }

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
                detectedIndices.addAll(hits);
            }
        }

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
            List<String> types = entry.getVulnerabilityTypes();
            if (types == null || types.isEmpty()) {
                continue;
            }
            List<Integer> entryCweIds = positiveIds(entry.getCweIds());
            List<Integer> entryWascIds = positiveIds(entry.getWascIds());
            boolean multiType = types.size() > 1;
            for (String rawType : types) {
                String trimmedType = rawType.trim();
                VulnerabilityType known = findKnownType(trimmedType);
                String displayType = known != null ? known.name() : trimmedType;
                String normalizedType = displayType.toUpperCase(Locale.ROOT);
                String rowSignature = keyPrefix(url, method) + normalizedType;
                if (!seenRowSignatures.add(rowSignature)) {
                    continue;
                }
                List<Integer> rowCweIds =
                        resolveAxisIds(
                                entryCweIds,
                                multiType,
                                known != null,
                                known == null ? null : known.getCweID());
                List<Integer> rowWascIds =
                        resolveAxisIds(
                                entryWascIds,
                                multiType,
                                known != null,
                                known == null ? null : known.getWascID());
                String firstCwe = rowCweIds.isEmpty() ? null : CWE_PREFIX + rowCweIds.get(0);
                String firstWasc = rowWascIds.isEmpty() ? null : rowWascIds.get(0).toString();
                int rowIndex = rowsOut.size();
                rowsOut.add(new Finding(url, displayType, null, null, firstCwe, firstWasc, method));
                addExpectedAxisKeys(
                        keyToRows, rowIndex, url, method, normalizedType, rowCweIds, rowWascIds);
                if (method != null) {
                    addExpectedAxisKeys(
                            keyToRows,
                            rowIndex,
                            url,
                            METHOD_ANY,
                            normalizedType,
                            rowCweIds,
                            rowWascIds);
                }
            }
        }
        return keyToRows;
    }

    private static VulnerabilityType findKnownType(String typeName) {
        try {
            return VulnerabilityType.valueOf(typeName.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException unknownType) {
            return null;
        }
    }

    private static List<Integer> positiveIds(List<Integer> ids) {
        if (ids == null) {
            return null;
        }
        Set<Integer> filtered = new LinkedHashSet<>();
        for (Integer id : ids) {
            if (id != null && id > 0) {
                filtered.add(id);
            }
        }
        return new ArrayList<>(filtered);
    }

    private static List<Integer> resolveAxisIds(
            List<Integer> entryIds, boolean multiType, boolean knownType, Integer enumId) {
        Integer positiveEnumId = (enumId != null && enumId > 0) ? enumId : null;
        if (entryIds == null) {
            return positiveEnumId == null
                    ? Collections.emptyList()
                    : Collections.singletonList(positiveEnumId);
        }
        if (multiType && knownType) {
            if (positiveEnumId == null) {
                return Collections.emptyList();
            }
            return entryIds.contains(positiveEnumId)
                    ? Collections.singletonList(positiveEnumId)
                    : Collections.emptyList();
        }
        return entryIds;
    }

    private static void addExpectedAxisKeys(
            Map<String, Set<Integer>> keyToRows,
            int rowIndex,
            String url,
            String method,
            String type,
            List<Integer> cweIds,
            List<Integer> wascIds) {
        addKey(keyToRows, typeKey(url, method, type), rowIndex);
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
    private static List<String> keysForFinding(String url, Finding finding) {
        String method =
                (finding.getMethod() != null && !finding.getMethod().trim().isEmpty())
                        ? finding.getMethod().trim().toUpperCase(Locale.ROOT)
                        : METHOD_ANY;
        List<String> keys = new ArrayList<>(6);
        String cwe = normalizeNumericId(finding.getCwe());
        String wasc = normalizeNumericId(finding.getWascId());
        for (String keyMethod : Arrays.asList(method, null)) {
            if (finding.getType() != null && !finding.getType().trim().isEmpty()) {
                keys.add(typeKey(url, keyMethod, finding.getType()));
            }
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

    private static String typeKey(String url, String method, String typeName) {
        return AXIS_TYPE
                + KEY_SEPARATOR
                + keyPrefix(url, method)
                + typeName.trim().toUpperCase(Locale.ROOT);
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
