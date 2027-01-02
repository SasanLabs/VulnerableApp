/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.benchmark.service;

import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.type.TypeFactory;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.sasanlabs.benchmark.model.DastGroundTruthEntry;
import org.sasanlabs.benchmark.model.DastVulnerability;
import org.sasanlabs.benchmark.model.ExpectedIssue;
import org.sasanlabs.benchmark.model.SastGroundTruthEntry;
import org.sasanlabs.benchmark.model.ScanType;
import org.sasanlabs.internal.utility.Variant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

/** Reads standalone or facade ground truth without changing the scanner-facing endpoints. */
@Service
public class BenchmarkGroundTruthProvider {
    private static final Logger LOGGER = LogManager.getLogger(BenchmarkGroundTruthProvider.class);

    private final RestTemplate restTemplate;
    private final IExpectedIssuesProvider localIssues;
    private final ObjectMapper objectMapper;
    private final String dastUrl;
    private final String localDastUrl;
    private final String sastUrl;
    private final boolean multiApplication;
    private final String applicationName;

    public BenchmarkGroundTruthProvider(
            RestTemplate restTemplate,
            IExpectedIssuesProvider localIssues,
            ObjectMapper objectMapper,
            @Value("${benchmark.dast.ground-truth.url}") String dastUrl,
            @Value(
                            "${benchmark.dast.ground-truth.fallback-url:http://localhost:${server.port:9090}${server.servlet.context-path:/VulnerableApp}/scanner/dast}")
                    String localDastUrl,
            @Value("${benchmark.sast.ground-truth.url:}") String sastUrl,
            @Value("${benchmark.multi-application:false}") boolean multiApplication,
            @Value("${benchmark.application-name:VulnerableApp}") String applicationName) {
        this.restTemplate = restTemplate;
        this.localIssues = localIssues;
        this.objectMapper = objectMapper;
        this.dastUrl = dastUrl;
        this.localDastUrl = localDastUrl;
        this.sastUrl = sastUrl;
        this.multiApplication = multiApplication;
        this.applicationName = applicationName;
    }

    Map<String, List<DastGroundTruthEntry>> loadDast() throws IOException {
        if (dastUrl != null && !dastUrl.isBlank()) {
            try {
                return fetch(
                        dastUrl,
                        multiApplication,
                        DastGroundTruthEntry.class,
                        BenchmarkGroundTruthProvider::validateDastRows);
            } catch (IOException failure) {
                if (!multiApplication && dastUrl.equals(localDastUrl)) {
                    throw failure;
                }
                logFallback(ScanType.DAST, dastUrl, failure);
            }
        }
        return fetch(
                localDastUrl,
                false,
                DastGroundTruthEntry.class,
                BenchmarkGroundTruthProvider::validateDastRows);
    }

    /** SAST rows stay {@link ExpectedIssue}s so their {@code lineCount} reaches the matcher. */
    Map<String, List<ExpectedIssue>> loadSast() throws IOException {
        if (sastUrl != null && !sastUrl.isBlank()) {
            try {
                return fetch(
                        sastUrl,
                        multiApplication,
                        SastGroundTruthEntry.class,
                        BenchmarkGroundTruthProvider::toExpectedIssues);
            } catch (IOException failure) {
                logFallback(ScanType.SAST, sastUrl, failure);
            }
        }
        return Map.of(applicationName, localIssues.getExpectedIssues());
    }

    private static void logFallback(ScanType type, String url, IOException failure) {
        LOGGER.warn(
                "Unable to load {} ground truth from {}; using local ground truth",
                type,
                url,
                failure);
    }

    /** Several applications answer with an object keyed by application, one with its array. */
    private <D, T> Map<String, List<T>> fetch(
            String url, boolean keyedByApplication, Class<D> rowClass, RowConverter<D, T> converter)
            throws IOException {
        String body;
        try {
            body = restTemplate.getForObject(url, String.class);
        } catch (RuntimeException failure) {
            // A bad URL, header or redirect can throw more than RestClientException.
            throw new IOException("Failed to fetch ground truth from " + url, failure);
        }
        if (body == null) {
            throw new IOException("Empty ground truth response from " + url);
        }
        TypeFactory types = objectMapper.getTypeFactory();
        JavaType rows = types.constructCollectionType(List.class, rowClass);
        Map<String, List<D>> rowsByApplication;
        if (keyedByApplication) {
            JavaType name = types.constructType(String.class);
            rowsByApplication =
                    objectMapper.readValue(
                            body, types.constructMapType(LinkedHashMap.class, name, rows));
        } else {
            rowsByApplication =
                    Collections.singletonMap(applicationName, objectMapper.readValue(body, rows));
        }
        if (rowsByApplication == null || rowsByApplication.isEmpty()) {
            throw new IOException("No applications in the ground truth from " + url);
        }
        Map<String, List<T>> groundTruth = new LinkedHashMap<>();
        for (Map.Entry<String, List<D>> app : rowsByApplication.entrySet()) {
            if (app.getKey().isBlank() || app.getValue() == null) {
                throw new IOException("Each application needs a name and an array of rows");
            }
            groundTruth.put(app.getKey(), converter.convert(app.getValue()));
        }
        return groundTruth;
    }

    private interface RowConverter<D, T> {
        List<T> convert(List<D> entries) throws IOException;
    }

    /**
     * A missing or null {@code lineCount} is 1, as for a CSV row without one. {@code
     * numberOfSources} is not used for scoring and is 0 when omitted.
     */
    private static List<ExpectedIssue> toExpectedIssues(List<SastGroundTruthEntry> entries)
            throws IOException {
        List<ExpectedIssue> rows = new ArrayList<>();
        for (SastGroundTruthEntry entry : entries) {
            if (entry == null) {
                throw new IOException("Ground truth row must be an object");
            }
            if (entry.getFilePath() == null
                    || entry.getFilePath().isBlank()
                    || entry.getLine() == null
                    || entry.getLine() < 1) {
                throw new IOException(
                        "SAST ground truth requires a nonblank filePath and a positive line");
            }
            String label = entry.getType();
            String cwe = entry.getCwe();
            if ((label == null || label.isBlank()) && (cwe == null || cwe.isBlank())) {
                throw new IOException("SAST ground truth requires type or cwe");
            }
            int lineCount = 1;
            if (entry.getLineCount() != null) {
                if (entry.getLineCount() < 1) {
                    throw new IOException(
                            "SAST ground truth lineCount must be an integer from 1 to "
                                    + Integer.MAX_VALUE);
                }
                lineCount = entry.getLineCount();
            }
            int numberOfSources =
                    entry.getNumberOfSources() == null ? 0 : entry.getNumberOfSources();
            rows.add(
                    new ExpectedIssue(
                            cwe,
                            label,
                            entry.getFilePath(),
                            entry.getLine(),
                            numberOfSources,
                            lineCount));
        }
        return rows;
    }

    private static List<DastGroundTruthEntry> validateDastRows(List<DastGroundTruthEntry> entries)
            throws IOException {
        List<DastGroundTruthEntry> validated = new ArrayList<>(entries.size());
        for (DastGroundTruthEntry entry : entries) {
            if (entry == null) {
                throw new IOException("Ground truth row must be an object");
            }
            if (entry.getUrl() == null || entry.getUrl().isBlank()) {
                throw new IOException("DAST ground truth requires a nonempty url");
            }
            if (entry.getVariant() == null) {
                throw new IOException("DAST ground truth requires a SECURE or UNSECURE variant");
            }
            List<DastVulnerability> vulnerabilities = entry.getVulnerabilities();
            if (vulnerabilities != null) {
                if (entry.getVariant() == Variant.UNSECURE && vulnerabilities.isEmpty()) {
                    throw new IOException(
                            "UNSECURE DAST ground truth vulnerabilities cannot be empty");
                }
                for (DastVulnerability vuln : vulnerabilities) {
                    if (vuln == null) {
                        throw new IOException("DAST vulnerability entry must be an object");
                    }
                    validateIds(vuln.getCweIds(), DastVulnerability.FIELD_CWE_IDS);
                    validateIds(vuln.getWascIds(), DastVulnerability.FIELD_WASC_IDS);
                }
            }
            validated.add(entry);
        }
        return validated;
    }

    private static void validateIds(List<Integer> ids, String fieldName) throws IOException {
        if (ids == null) {
            return;
        }
        for (Integer id : ids) {
            if (id == null) {
                throw new IOException("DAST ground truth " + fieldName + " cannot contain null");
            }
        }
    }
}
