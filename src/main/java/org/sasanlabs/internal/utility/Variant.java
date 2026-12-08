/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.internal.utility;

/**
 * Signifies different implementation variants in terms of how secure they are. So the secure one is
 * considered by creators of this repo as being non-exploitable and, consequently, unsecure as
 * exploitable.
 *
 * @author Kamil Nowak nowakkamil@yahoo.com
 */
public enum Variant {
    UNSECURE,
    SECURE
}
