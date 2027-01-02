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
import org.sasanlabs.beans.ScannerResponseBean;
import org.sasanlabs.benchmark.model.BenchmarkMetrics;
import org.sasanlabs.benchmark.model.BenchmarkResult;
import org.sasanlabs.benchmark.model.Finding;
import org.sasanlabs.benchmark.model.ScannerFindings;
import org.sasanlabs.internal.utility.Protocol;
import org.sasanlabs.vulnerability.types.VulnerabilityType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

/**
 * Compares scanner findings against VulnerableApp's DAST ground truth (fetched from the {@code
 * /scanner/dast} HTTP endpoint) and produces coverage / missed / unmatched metrics.
 *
 * <p>The ground-truth source is an HTTP URL rather than an in-process bean so the comparator works
 * unchanged when VulnerableApp is composed behind VulnerableApp-facade with other backing apps —
 * point the property at the facade's aggregated endpoint and coverage reflects the full attack
 * surface.
 *
 * <p>Matching is set-based and tolerant to scanner-specific vocabularies: a scanner finding matches
 * a ground-truth row when the URL agrees AND <em>any one of</em> the type-name, CWE, or WASC axes
 * agrees. Scanners that don't speak {@link VulnerabilityType} names (most of them) can therefore
 * still be graded by emitting a CWE or WASC ID alongside their finding.
 *
 * <p>The ground truth says whether each entry is HTTP or WebSocket. HTTP entries are keyed by URL
 * and request method; WebSocket entries are keyed by URL alone, because a WebSocket level is always
 * opened with a GET handshake and that method says nothing about which frames were tested.
 *
 * <p>Only {@code UNSECURE} ground-truth entries count toward expected — a scanner finding against a
 * {@code SECURE} URL is treated as unmatched (out of scope rather than a true false positive, since
 * hardening / SSL-style alerts on a SECURE URL aren't modelled here as vulnerabilities).
 */
@Service
public class DastBenchmarkStrategy implements BenchmarkStrategy {

    private static final Logger LOGGER = LogManager.getLogger(DastBenchmarkStrategy.class);

    private static final String UNSECURE_VARIANT = "UNSECURE";
    private static final String SECURE_VARIANT = "SECURE";
    private static final String LEVEL_SECURE_VARIANT = "LEVEL_SECURE";
    private static final String KEY_SEPARATOR = "::";
    private static final String AXIS_TYPE = "TYPE";
    private static final String AXIS_CWE = "CWE";
    private static final String AXIS_WASC = "WASC";
    private static final String METHOD_ANY = "ANY";

    private final RestTemplate restTemplate;
    private final String groundTruthUrl;

    /**
     * The context path this instance is served under, used to reduce scanner findings and
     * ground-truth entries to a common key. Read from configuration rather than hardcoded: {@code
     * benchmark.dast.ground-truth.url} already follows {@code server.servlet.context-path}, so a
     * fixed value here would disagree with the very URLs it is comparing. Empty for a root
     * deployment, which strips nothing.
     */
    private final String contextPath;

    public DastBenchmarkStrategy(
            RestTemplate restTemplate,
            @Value("${benchmark.dast.ground-truth.url}") String groundTruthUrl,
            @Value("${server.servlet.context-path:}") String contextPath) {
        this.restTemplate = restTemplate;
        this.groundTruthUrl = groundTruthUrl;
        this.contextPath = contextPath;
    }

    @Override
    public BenchmarkResult compare(ScannerFindings input) throws IOException {
        List<ScannerResponseBean> groundTruth = fetchGroundTruth();

        List<Finding> expectedRows = new ArrayList<>();
        Map<String, Set<Integer>> keyToExpected =
                buildVariantIndex(groundTruth, false, expectedRows);

        List<Finding> secureRows = new ArrayList<>();
        Map<String, Set<Integer>> keyToSecure = buildVariantIndex(groundTruth, true, secureRows);

        Set<Integer> detectedIndices = new LinkedHashSet<>();
        Set<Integer> falsePositiveIndices = new LinkedHashSet<>();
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

            Set<Integer> expectedHits = findMatchingRows(keys, keyToExpected);
            if (!expectedHits.isEmpty()) {
                detectedIndices.addAll(expectedHits);
                continue;
            }
            Set<Integer> secureHits = findMatchingRows(keys, keyToSecure);
            if (!secureHits.isEmpty()) {
                falsePositiveIndices.addAll(secureHits);
            } else {
                unmatchedItems.add(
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

        int falsePositives = falsePositiveIndices.size();
        int trueNegatives = secureRows.size() - falsePositives;
        BenchmarkMetrics metrics =
                BenchmarkMetrics.of(detected, missedItems.size(), falsePositives, trueNegatives);

        return new BenchmarkResult(
                input.getTool(),
                coverage,
                totalExpected,
                detected,
                missedItems.size(),
                unmatchedItems.size(),
                detectedItems,
                missedItems,
                unmatchedItems,
                metrics);
    }

    private static Set<Integer> findMatchingRows(
            List<String> keys, Map<String, Set<Integer>> index) {
        Set<Integer> hits = new LinkedHashSet<>();
        for (String key : keys) {
            Set<Integer> rows = index.get(key);
            if (rows != null) {
                hits.addAll(rows);
            }
        }
        return hits;
    }

    private static boolean isSecureVariant(String variant) {
        return SECURE_VARIANT.equalsIgnoreCase(variant)
                || LEVEL_SECURE_VARIANT.equalsIgnoreCase(variant);
    }

    private List<ScannerResponseBean> fetchGroundTruth() throws IOException {
        try {
            ScannerResponseBean[] response =
                    restTemplate.getForObject(groundTruthUrl, ScannerResponseBean[].class);
            return (response == null) ? Collections.emptyList() : Arrays.asList(response);
        } catch (RestClientException rce) {
            throw new IOException("Failed to fetch DAST ground truth from " + groundTruthUrl, rce);
        }
    }

    private Map<String, Set<Integer>> buildVariantIndex(
            List<ScannerResponseBean> groundTruth, boolean secureOnly, List<Finding> rowsOut) {
        Map<String, Set<Integer>> keyToRows = new LinkedHashMap<>();
        Set<String> seenRowSignatures = new HashSet<>();
        for (ScannerResponseBean entry : groundTruth) {
            boolean matchesVariant =
                    secureOnly
                            ? isSecureVariant(entry.getVariant())
                            : UNSECURE_VARIANT.equalsIgnoreCase(entry.getVariant());
            if (!matchesVariant) {
                continue;
            }
            String url = normalizeUrl(entry.getUrl(), contextPath);
            String method =
                    Protocol.orDefault(entry.getProtocol())
                            .getMethodIfApplicable(
                                    (entry.getRequestMethod() != null)
                                            ? entry.getRequestMethod().name()
                                            : METHOD_ANY);
            List<VulnerabilityType> types = entry.getVulnerabilityTypes();
            if (types == null) {
                continue;
            }
            for (VulnerabilityType type : types) {
                String rowSignature = keyPrefix(url, method) + type.name();
                if (!seenRowSignatures.add(rowSignature)) {
                    continue;
                }
                int rowIndex = rowsOut.size();
                rowsOut.add(buildExpectedFinding(url, type, method));
                addAxisKeys(keyToRows, rowIndex, url, method, type);
                if (method != null) {
                    addAxisKeys(keyToRows, rowIndex, url, METHOD_ANY, type);
                }
            }
        }
        return keyToRows;
    }

    private static void addAxisKeys(
            Map<String, Set<Integer>> keyToRows,
            int rowIndex,
            String url,
            String method,
            VulnerabilityType type) {
        addKey(keyToRows, typeKey(url, method, type.name()), rowIndex);
        Integer cweId = type.getCweID();
        if (cweId != null && cweId > 0) {
            addKey(keyToRows, cweKey(url, method, cweId.toString()), rowIndex);
        }
        Integer wascId = type.getWascID();
        if (wascId != null && wascId > 0) {
            addKey(keyToRows, wascKey(url, method, wascId.toString()), rowIndex);
        }
    }

    private static Finding buildExpectedFinding(String url, VulnerabilityType type, String method) {
        String cwe = (type.getCweID() != null) ? "CWE-" + type.getCweID() : null;
        String wasc = (type.getWascID() != null) ? type.getWascID().toString() : null;
        return new Finding(url, type.name(), null, null, cwe, wasc, method);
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
        for (String keyMethod : Arrays.asList(method, null)) {
            if (finding.getType() != null && !finding.getType().trim().isEmpty()) {
                keys.add(typeKey(url, keyMethod, finding.getType()));
            }
            String cwe = normalizeNumericId(finding.getCwe());
            if (!cwe.isEmpty()) {
                keys.add(cweKey(url, keyMethod, cwe));
            }
            String wasc = normalizeNumericId(finding.getWascId());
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
