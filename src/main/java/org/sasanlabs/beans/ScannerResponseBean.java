/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.beans;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import org.sasanlabs.internal.utility.Protocol;
import org.sasanlabs.vulnerability.types.VulnerabilityType;
import org.springframework.web.bind.annotation.RequestMethod;

/**
 * This class represents the response which is used by the scanners for executing attacks on the
 * VulnerableApp applications. This response bean is self-sufficient for scanners to know about all
 * the exposed vulnerabilities by the application.
 *
 * <p><a href="https://github.com/SasanLabs/VulnerableApp/issues/130">For more information on how
 * scanners can use this response.</a>
 *
 * @author KSASAN preetkaran20@gmail.com
 */
public class ScannerResponseBean {

    @JsonProperty("url")
    private String url;

    @JsonProperty("variant")
    private String variant;

    @JsonProperty("method")
    private RequestMethod requestMethod;

    @JsonProperty("protocol")
    private Protocol protocol;

    @JsonProperty("vulnerabilityTypes")
    private List<VulnerabilityType> vulnerabilityTypes;

    @JsonProperty("cweIds")
    private List<Integer> cweIds;

    @JsonProperty("wascIds")
    private List<Integer> wascIds;

    @JsonCreator
    public ScannerResponseBean(
            @JsonProperty("url") String url,
            @JsonProperty("variant") String variant,
            @JsonProperty("method") RequestMethod requestMethod,
            @JsonProperty("protocol") Protocol protocol,
            @JsonProperty("vulnerabilityTypes") List<VulnerabilityType> vulnerabilityTypes) {
        this.url = url;
        this.variant = variant;
        this.requestMethod = requestMethod;
        this.protocol = Protocol.orDefault(protocol);
        this.vulnerabilityTypes = vulnerabilityTypes;

        this.cweIds = extractCweIds(vulnerabilityTypes);
        this.wascIds = extractWascIds(vulnerabilityTypes);
    }

    private List<Integer> extractCweIds(List<VulnerabilityType> types) {
        if (types == null) {
            return Collections.emptyList();
        }

        return types.stream()
                .map(VulnerabilityType::getCweID)
                .filter(id -> id != null && id > 0)
                .distinct()
                .sorted()
                .collect(Collectors.toList());
    }

    private List<Integer> extractWascIds(List<VulnerabilityType> types) {
        if (types == null) {
            return Collections.emptyList();
        }

        return types.stream()
                .map(VulnerabilityType::getWascID)
                .filter(id -> id != null && id > 0)
                .distinct()
                .sorted()
                .collect(Collectors.toList());
    }

    public String getUrl() {
        return url;
    }

    public String getVariant() {
        return variant;
    }

    public RequestMethod getRequestMethod() {
        return requestMethod;
    }

    public Protocol getProtocol() {
        return protocol;
    }

    public List<VulnerabilityType> getVulnerabilityTypes() {
        return vulnerabilityTypes;
    }

    public List<Integer> getCweIds() {
        return cweIds;
    }

    public List<Integer> getWascIds() {
        return wascIds;
    }
}
