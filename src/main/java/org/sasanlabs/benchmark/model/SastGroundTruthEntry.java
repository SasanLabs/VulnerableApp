/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.benchmark.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/** One entry from a {@code /scanner/sast} ground-truth response. */
@JsonIgnoreProperties(ignoreUnknown = true)
public class SastGroundTruthEntry {

    public static final String FIELD_FILE_PATH = "filePath";
    public static final String FIELD_LINE = "line";
    public static final String FIELD_TYPE = "type";
    public static final String FIELD_CWE = "cwe";
    public static final String FIELD_NUMBER_OF_SOURCES = "numberOfSources";
    public static final String FIELD_LINE_COUNT = "lineCount";

    private final String filePath;
    private final Integer line;
    private final String type;
    private final String cwe;
    private final Integer numberOfSources;
    private final Integer lineCount;

    @JsonCreator
    public SastGroundTruthEntry(
            @JsonProperty(FIELD_FILE_PATH) String filePath,
            @JsonProperty(FIELD_LINE) Integer line,
            @JsonProperty(FIELD_TYPE) String type,
            @JsonProperty(FIELD_CWE) String cwe,
            @JsonProperty(FIELD_NUMBER_OF_SOURCES) Integer numberOfSources,
            @JsonProperty(FIELD_LINE_COUNT) Integer lineCount) {
        this.filePath = filePath;
        this.line = line;
        this.type = type;
        this.cwe = cwe;
        this.numberOfSources = numberOfSources;
        this.lineCount = lineCount;
    }

    public String getFilePath() {
        return filePath;
    }

    public Integer getLine() {
        return line;
    }

    public String getType() {
        return type;
    }

    public String getCwe() {
        return cwe;
    }

    public Integer getNumberOfSources() {
        return numberOfSources;
    }

    public Integer getLineCount() {
        return lineCount;
    }
}
