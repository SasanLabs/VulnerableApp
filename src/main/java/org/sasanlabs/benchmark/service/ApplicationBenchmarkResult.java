/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.benchmark.service;

import java.util.List;
import java.util.Map;
import org.sasanlabs.benchmark.model.BenchmarkResult;
import org.sasanlabs.benchmark.model.Finding;

/** Each application's result, and the findings that belong to no single application. */
public record ApplicationBenchmarkResult(
        Map<String, BenchmarkResult> applications, List<Finding> unattributed) {}
