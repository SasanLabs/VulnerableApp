/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.benchmark.service;

import java.util.List;
import org.sasanlabs.benchmark.model.Finding;

/** Matches a finding whose CWE ID is one of the expected CWE IDs. */
record CweMatcher(List<Integer> cweIds) implements ExpectedFindingMatcher {

    @Override
    public boolean matches(Finding finding) {
        String id = DastBenchmarkStrategy.normalizeNumericId(finding.getCwe());
        return cweIds.stream().anyMatch(expected -> expected.toString().equals(id));
    }
}
