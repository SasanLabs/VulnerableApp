/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.internal.utility.annotations;

/**
 * This class represents the location of the parameter in Request.
 *
 * @author KSASAN preetkaran20@gmail.com
 */
public enum RequestParameterLocation {
    BODY,
    HEADER,
    COOKIE,
    QUERY_PARAM,
    PATH_PARAM
}
