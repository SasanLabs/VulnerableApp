/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.benchmark.service;

/**
 * An endpoint of one application.
 *
 * @param url the path without scheme, host, context path or query string
 * @param method the HTTP method, or {@code null} for a WebSocket endpoint, which has only a URL
 */
record EndpointKey(String url, String method) {}
