/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.benchmark.service;

import java.util.List;
import org.sasanlabs.benchmark.model.BenchmarkResult;
import org.sasanlabs.benchmark.model.ScannerFindings;

/**
 * Scores the findings of one application against that application's ground truth. Each
 * implementation owns the matching rules for one scan type.
 *
 * @param <T> the ground-truth row of the scan type
 */
public interface BenchmarkStrategy<T> {

    BenchmarkResult compare(ScannerFindings findings, List<T> groundTruth);
}
