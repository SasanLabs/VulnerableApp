/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.benchmark.service;

import java.util.List;
import org.sasanlabs.benchmark.model.Finding;

/** Matches a finding whose WASC ID is one of the expected WASC IDs. */
record WascMatcher(List<Integer> wascIds) implements ExpectedFindingMatcher {

    @Override
    public boolean matches(Finding finding) {
        String id = DastBenchmarkStrategy.normalizeNumericId(finding.getWascId());
        return wascIds.stream().anyMatch(expected -> expected.toString().equals(id));
    }
}
