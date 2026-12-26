/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.benchmark.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * A single scanner finding. DAST findings populate {@code url} + {@code cwe} and/or {@code wascId}
 * (and optionally {@code method}); {@code type} is not used for DAST matching. SAST findings
 * populate {@code filePath} + {@code line} + {@code type} (and optionally {@code cwe}). Unused
 * fields are omitted from the serialized output.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class Finding {

    @JsonProperty("url")
    private String url;

    @JsonProperty("type")
    private String type;

    @JsonProperty("filePath")
    private String filePath;

    @JsonProperty("line")
    private Integer line;

    @JsonProperty("cwe")
    private String cwe;

    @JsonProperty("wascId")
    private String wascId;

    @JsonProperty("method")
    private String method;

    @JsonProperty("application")
    private String application;

    @JsonCreator
    public Finding(
            @JsonProperty("url") String url,
            @JsonProperty("type") String type,
            @JsonProperty("filePath") String filePath,
            @JsonProperty("line") Integer line,
            @JsonProperty("cwe") String cwe,
            @JsonProperty("wascId") String wascId,
            @JsonProperty("method") String method,
            @JsonProperty("application") String application) {
        this.url = url;
        this.type = type;
        this.filePath = filePath;
        this.line = line;
        this.cwe = cwe;
        this.wascId = wascId;
        this.method = method;
        this.application = application;
    }

    public Finding(
            String url,
            String type,
            String filePath,
            Integer line,
            String cwe,
            String wascId,
            String method) {
        this(url, type, filePath, line, cwe, wascId, method, null);
    }

    public String getApplication() {
        return application;
    }

    public Finding withApplication(String application) {
        return new Finding(url, type, filePath, line, cwe, wascId, method, application);
    }

    public Finding(
            String url, String type, String filePath, Integer line, String cwe, String wascId) {
        this(url, type, filePath, line, cwe, wascId, null);
    }

    public Finding(String url, String type, String filePath, Integer line, String cwe) {
        this(url, type, filePath, line, cwe, null, null);
    }

    public Finding(String url, String type) {
        this(url, type, null, null, null, null, null);
    }

    public String getUrl() {
        return url;
    }

    public String getType() {
        return type;
    }

    public String getFilePath() {
        return filePath;
    }

    public Integer getLine() {
        return line;
    }

    public String getCwe() {
        return cwe;
    }

    public String getWascId() {
        return wascId;
    }

    public String getMethod() {
        return method;
    }
}
