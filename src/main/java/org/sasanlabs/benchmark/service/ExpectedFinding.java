/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.benchmark.service;

import java.util.ArrayList;
import java.util.List;
import org.sasanlabs.benchmark.model.Finding;

/** One expected vulnerability of an endpoint. Its CWE and WASC IDs are alternative names for it. */
class ExpectedFinding {

    private final String label;
    private final List<Integer> cweIds;
    private final List<Integer> wascIds;
    private final List<ExpectedFindingMatcher> matchers = new ArrayList<>();

    ExpectedFinding(String label, List<Integer> cweIds, List<Integer> wascIds) {
        this.label = label;
        this.cweIds = cweIds;
        this.wascIds = wascIds;
        if (!cweIds.isEmpty()) {
            matchers.add(new CweMatcher(cweIds));
        }
        if (!wascIds.isEmpty()) {
            matchers.add(new WascMatcher(wascIds));
        }
        if (label != null) {
            matchers.add(new LabelMatcher(label));
        }
    }

    boolean matches(Finding finding) {
        return matchers.stream().anyMatch(matcher -> matcher.matches(finding));
    }

    /** How many matchers agree, to prefer the closest of several matching vulnerabilities. */
    long matchCount(Finding finding) {
        return matchers.stream().filter(matcher -> matcher.matches(finding)).count();
    }

    /** Whether any finding could match this vulnerability. */
    boolean isMatchable() {
        return !matchers.isEmpty();
    }

    Finding toFinding(EndpointKey endpoint) {
        return new Finding(
                endpoint.url(),
                label,
                null,
                null,
                cweIds.isEmpty() ? null : "CWE-" + cweIds.get(0),
                wascIds.isEmpty() ? null : wascIds.get(0).toString(),
                endpoint.method());
    }
}
