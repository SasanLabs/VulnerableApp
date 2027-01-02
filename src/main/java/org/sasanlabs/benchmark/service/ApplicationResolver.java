/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.benchmark.service;

import java.util.Optional;
import org.sasanlabs.benchmark.model.Finding;

/** Decides which application a scanner finding belongs to. */
public interface ApplicationResolver {

    /** The application's name, or empty when no application, or more than one, fits. */
    Optional<String> resolve(Finding finding);
}
