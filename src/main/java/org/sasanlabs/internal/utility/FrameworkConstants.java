/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.internal.utility;

/**
 * This is the Framework Constants which are used internally by the VulnerableApp Framework.
 *
 * @author preetkaran20@gmail.com KSASAN
 */
public interface FrameworkConstants {

    // Site map related constants
    String GENERAL_XML_HEADER = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n";
    String SITEMAP_URLSET_TAG_START =
            "<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\" >\n";
    String SITEMAP_URL_TAG_START = "<url>";
    String SITEMAP_URL_TAG_END = "</url>";
    String SITEMAP_LOC_TAG_START = "<loc>";
    String SITEMAP_LOC_TAG_END = "</loc>";
    String SITEMAP_URLSET_TAG_END = "</urlset>";

    // HTML site map related constants
    String SITEMAP_HTML_DOCUMENT_START =
            "<!DOCTYPE html>\n"
                    + "<html lang=\"en\">\n"
                    + "<head>\n"
                    + "<meta charset=\"UTF-8\">\n"
                    + "<title>VulnerableApp Sitemap</title>\n"
                    + "</head>\n"
                    + "<body>\n"
                    + "<h1>VulnerableApp Sitemap</h1>\n";
    String SITEMAP_HTML_DOCUMENT_END = "</body>\n</html>\n";

    String HTTP = "http://";
    String HTTPS = "https://";

    String WWW = "www.";
    String COLON = ":";
    String SLASH = "/";
    String NEXT_LINE = "\n";

    // As VulnerableApp is added to each URL hence creating a constant for reference.
    String VULNERABLE_APP = "VulnerableApp";

    // A WebSocket handshake lives under its own prefix, separate from REST mappings, so the two
    // transports never collide on the same path.
    String WEBSOCKET_PATH_PREFIX = "ws";
}
