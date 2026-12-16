/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.internal.utility;

/**
 * Generic Internal Utility class.
 *
 * @author KSASAN preetkaran20@gmail.com
 */
public final class GenericUtils {

    public static final String LOCALHOST = "127.0.0.1";

    private GenericUtils() {}

    /**
     * @deprecated
     * @param payload
     * @return
     */
    @Deprecated
    public static String wrapPayloadInGenericVulnerableAppTemplate(String payload) {
        String generalPayload =
                "<html><title>Security Testing</title><body><h1>Vulnerable Application </h1> %s </body></html>";
        return String.format(generalPayload, payload);
    }

    /**
     * Returns the exception's message followed by its cause, the way Spring 5 composed exception
     * messages. Spring 6 stopped appending the cause, which hid the database error text that the
     * error-based levels are meant to leak.
     */
    public static String withCause(Exception ex) {
        return ex.getCause() == null
                ? ex.getMessage()
                : ex.getMessage() + "; nested exception is " + ex.getCause();
    }
}
