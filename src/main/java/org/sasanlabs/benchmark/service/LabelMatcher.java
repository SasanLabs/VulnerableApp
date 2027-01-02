/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.benchmark.service;

import org.sasanlabs.benchmark.model.Finding;

/** Matches a finding whose type is the expected label, ignoring case. */
record LabelMatcher(String label) implements ExpectedFindingMatcher {

    @Override
    public boolean matches(Finding finding) {
        return finding.getType() != null && label.equalsIgnoreCase(finding.getType().trim());
    }
}
