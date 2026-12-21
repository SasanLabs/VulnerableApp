/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.beans;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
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

    @JsonProperty("vulnerabilities")
    private final List<Vulnerability> vulnerabilities;

    public ScannerResponseBean(
            String url,
            String variant,
            RequestMethod requestMethod,
            Protocol protocol,
            List<VulnerabilityType> vulnerabilityTypes) {
        this.url = url;
        this.variant = variant;
        this.requestMethod = requestMethod;
        this.protocol = Protocol.orDefault(protocol);
        this.vulnerabilityTypes = vulnerabilityTypes;

        this.cweIds = extractCweIds(vulnerabilityTypes);
        this.wascIds = extractWascIds(vulnerabilityTypes);
        this.vulnerabilities = extractVulnerabilities(vulnerabilityTypes);
    }

    private List<Vulnerability> extractVulnerabilities(List<VulnerabilityType> types) {
        if (types == null) {
            return Collections.emptyList();
        }

        return Collections.unmodifiableList(
                types.stream()
                        .filter(Objects::nonNull)
                        .distinct()
                        .map(
                                type ->
                                        new Vulnerability(
                                                type.name(),
                                                positiveSingleton(type.getCweID()),
                                                positiveSingleton(type.getWascID())))
                        .collect(Collectors.toList()));
    }

    private static List<Integer> positiveSingleton(Integer id) {
        return (id != null && id > 0) ? Collections.singletonList(id) : Collections.emptyList();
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

    public List<Vulnerability> getVulnerabilities() {
        return vulnerabilities;
    }

    /** One expected vulnerability on an endpoint, pairing its label with its own CWE/WASC IDs. */
    public static class Vulnerability {

        @JsonProperty("label")
        private final String label;

        @JsonProperty("cweIds")
        private final List<Integer> cweIds;

        @JsonProperty("wascIds")
        private final List<Integer> wascIds;

        public Vulnerability(String label, List<Integer> cweIds, List<Integer> wascIds) {
            this.label = label;
            this.cweIds =
                    cweIds == null
                            ? Collections.emptyList()
                            : Collections.unmodifiableList(new ArrayList<>(cweIds));
            this.wascIds =
                    wascIds == null
                            ? Collections.emptyList()
                            : Collections.unmodifiableList(new ArrayList<>(wascIds));
        }

        public String getLabel() {
            return label;
        }

        public List<Integer> getCweIds() {
            return cweIds;
        }

        public List<Integer> getWascIds() {
            return wascIds;
        }
    }
}
