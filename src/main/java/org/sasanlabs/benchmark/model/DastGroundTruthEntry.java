/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.benchmark.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import org.sasanlabs.internal.utility.Protocol;
import org.sasanlabs.internal.utility.Variant;

/** One entry from a {@code /scanner/dast} ground-truth response. */
@JsonIgnoreProperties(ignoreUnknown = true)
public class DastGroundTruthEntry {

    public static final String FIELD_URL = "url";
    public static final String FIELD_VARIANT = "variant";
    public static final String FIELD_METHOD = "method";
    public static final String FIELD_PROTOCOL = "protocol";
    public static final String FIELD_VULNERABILITIES = "vulnerabilities";

    private final String url;
    private final Variant variant;
    private final String method;
    private final Protocol protocol;
    private final List<DastVulnerability> vulnerabilities;

    @JsonCreator
    public DastGroundTruthEntry(
            @JsonProperty(FIELD_URL) String url,
            @JsonProperty(FIELD_VARIANT) Variant variant,
            @JsonProperty(FIELD_METHOD) String method,
            @JsonProperty(FIELD_PROTOCOL) Protocol protocol,
            @JsonProperty(FIELD_VULNERABILITIES) List<DastVulnerability> vulnerabilities) {
        this.url = url;
        this.variant = variant;
        this.method = method;
        this.protocol = protocol;
        this.vulnerabilities = vulnerabilities;
    }

    public String getUrl() {
        return url;
    }

    public Variant getVariant() {
        return variant;
    }

    public String getMethod() {
        return method;
    }

    public Protocol getProtocol() {
        return protocol;
    }

    public List<DastVulnerability> getVulnerabilities() {
        return vulnerabilities;
    }
}
