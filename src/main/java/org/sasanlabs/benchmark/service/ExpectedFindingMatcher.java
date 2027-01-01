/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.benchmark.service;

import org.sasanlabs.benchmark.model.Finding;

/** One way to recognise an expected vulnerability in a scanner finding. */
interface ExpectedFindingMatcher {

    boolean matches(Finding finding);
}
