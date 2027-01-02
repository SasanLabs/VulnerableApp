/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.benchmark.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * One row of SAST ground truth — a known vulnerability site in VulnerableApp's source tree, as
 * declared by {@code scanner/sast/expectedIssues.csv}. Used by the SAST benchmark strategy to
 * compare scanner findings against expected issues, and served as-is by {@code /scanner/sast}.
 */
public class ExpectedIssue {

    private static final String DEFAULT_VARIANT = "UNSECURE";
    private static final String SECURE_VARIANT = "SECURE";
    private static final String LEVEL_SECURE_VARIANT = "LEVEL_SECURE";

    private final String cwe;
    private final String vulnerabilityType;
    private final String filePath;
    private final int line;
    private final int numberOfSources;
    private final int lineCount;
    private final String variant;

    public ExpectedIssue(
            String cwe, String vulnerabilityType, String filePath, int line, int numberOfSources) {
        this(cwe, vulnerabilityType, filePath, line, numberOfSources, 1, DEFAULT_VARIANT);
    }

    public ExpectedIssue(
            String cwe,
            String vulnerabilityType,
            String filePath,
            int line,
            int numberOfSources,
            int lineCount) {
        this(cwe, vulnerabilityType, filePath, line, numberOfSources, lineCount, DEFAULT_VARIANT);
    }

    public ExpectedIssue(
            String cwe,
            String vulnerabilityType,
            String filePath,
            int line,
            int numberOfSources,
            int lineCount,
            String variant) {
        this.cwe = cwe;
        this.vulnerabilityType = vulnerabilityType;
        this.filePath = filePath;
        this.line = line;
        this.numberOfSources = numberOfSources;
        this.lineCount = lineCount;
        this.variant =
                (variant != null && !variant.trim().isEmpty()) ? variant.trim() : DEFAULT_VARIANT;
    }

    public String getCwe() {
        return cwe;
    }

    /**
     * Serialised as {@code type}, matching the scanner-facing contract shared with {@code Finding}.
     */
    @JsonProperty("type")
    public String getVulnerabilityType() {
        return vulnerabilityType;
    }

    public String getFilePath() {
        return filePath;
    }

    public int getLine() {
        return line;
    }

    public int getNumberOfSources() {
        return numberOfSources;
    }

    /**
     * Number of lines the vulnerable statement occupies, starting at {@link #getLine()}. A finding
     * on any line from {@code line} to {@code line + lineCount - 1} matches this row.
     */
    public int getLineCount() {
        return lineCount;
    }

    @JsonProperty("variant")
    public String getVariant() {
        return variant;
    }

    /** Whether this row represents a hardened/non-vulnerable {@code LEVEL_SECURE} site. */
    @JsonIgnore
    public boolean isSecure() {
        return SECURE_VARIANT.equalsIgnoreCase(variant)
                || LEVEL_SECURE_VARIANT.equalsIgnoreCase(variant);
    }
}
