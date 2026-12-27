/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.sasanlabs.beans.AllEndPointsResponseBean;
import org.sasanlabs.beans.LevelResponseBean;
import org.sasanlabs.beans.ScannerMetaResponseBean;
import org.sasanlabs.beans.ScannerResponseBean;
import org.sasanlabs.benchmark.model.ExpectedIssue;
import org.sasanlabs.benchmark.service.IExpectedIssuesProvider;
import org.sasanlabs.internal.utility.FrameworkConstants;
import org.sasanlabs.internal.utility.JSONSerializationUtils;
import org.sasanlabs.internal.utility.Protocol;
import org.sasanlabs.internal.utility.annotations.RequestParameterLocation;
import org.sasanlabs.service.IEndPointsInformationProvider;
import org.sasanlabs.vulnerability.types.VulnerabilityType;
import org.sasanlabs.vulnerableapp.facade.schema.VulnerabilityDefinition;
import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.HtmlUtils;

/**
 * @author KSASAN preetkaran20@gmail.com
 */
@Profile("public")
@RestController
public class VulnerableAppRestController {

    private static final String DEPRECATION_HEADER = "Deprecation";

    private static final String LINK_HEADER = "Link";

    private static final String SUNSET_HEADER = "Sunset";

    private static final String DAST_PATH = "scanner/dast";

    private final IEndPointsInformationProvider getAllSupportedEndPoints;

    private final IExpectedIssuesProvider expectedIssuesProvider;

    public VulnerableAppRestController(
            IEndPointsInformationProvider getAllSupportedEndPoints,
            IExpectedIssuesProvider expectedIssuesProvider) {
        this.getAllSupportedEndPoints = getAllSupportedEndPoints;
        this.expectedIssuesProvider = expectedIssuesProvider;
    }

    /**
     * @return Entire information for the application.
     * @throws JsonProcessingException if the information cannot be serialized to JSON
     */
    @GetMapping("/allEndPoint")
    public String allEndPoints() throws JsonProcessingException {
        return "<pre>"
                + JSONSerializationUtils.serializeWithPrettyPrintJSON(
                        getAllSupportedEndPoints.getSupportedEndPoints())
                + "</pre>";
    }

    /**
     * Endpoint used by VulnerableApp-nginx for making a distributed vulnerable application.
     *
     * @return List of {@link VulnerabilityDefinition}s.
     * @throws JsonProcessingException if the definitions cannot be processed
     */
    @GetMapping("/VulnerabilityDefinitions")
    public List<VulnerabilityDefinition> getVulnerabilityDefinitions()
            throws JsonProcessingException {
        return getAllSupportedEndPoints.getVulnerabilityDefinitions();
    }

    /**
     * This Endpoint is used to provide the entire information about the application like Supported
     * Vulnerabilities, Levels etc. Currently, our thought process is that UI can be built entirely
     * using this information alone, and we have built the UI by only using information provided by
     * this Rest Endpoint.
     *
     * <p>This is the backbone behind the entire UI of VulnerableApp.
     *
     * @return Entire information for the application.
     * @throws JsonProcessingException if the information cannot be processed
     */
    @GetMapping("/allEndPointJson")
    public List<AllEndPointsResponseBean> allEndPointsJsonResponse()
            throws JsonProcessingException {
        return getAllSupportedEndPoints.getSupportedEndPoints();
    }

    /**
     * This Endpoint is used to provide the vulnerability information which is useful for testing
     * scanners like ZAP/Burp
     *
     * @param request the incoming request, used to build the application base URL
     * @return {@link ScannerResponseBean}s wrapped in a response carrying the deprecation headers
     * @throws JsonProcessingException if the scanner information cannot be processed
     * @throws UnknownHostException if the host of the application cannot be resolved
     * @deprecated use {@code /scanner/dast}, which serves the same body under the name every
     *     application uses. This path stays until September 2027 so existing scanners keep working;
     *     its responses carry {@code Deprecation} and {@code Sunset} headers, plus a {@code Link}
     *     header identifying the successor.
     */
    @Deprecated(forRemoval = true)
    @GetMapping("/scanner")
    public ResponseEntity<List<ScannerResponseBean>> getScannerRelatedInformation(
            HttpServletRequest request) throws JsonProcessingException, UnknownHostException {
        String appUrl = applicationUrl(request);
        return ResponseEntity.ok()
                .header(DEPRECATION_HEADER, "@1786896221")
                .header(SUNSET_HEADER, "Thu, 30 Sep 2027 23:59:59 GMT")
                .header(LINK_HEADER, "<" + appUrl + DAST_PATH + ">; rel=\"successor-version\"")
                .body(getAllSupportedEndPoints.getScannerRelatedEndPointInformation(appUrl));
    }

    /**
     * Serves the same response as the deprecated bare {@code /scanner} endpoint, under the {@code
     * /scanner/dast} name used across the applications so that a scanner can ask every application
     * for its DAST ground truth the same way.
     *
     * @param request the incoming request, used to build the application base URL
     * @return {@link ScannerResponseBean}s
     * @throws JsonProcessingException if the scanner information cannot be processed
     * @throws UnknownHostException if the host of the application cannot be resolved
     */
    @GetMapping("/scanner/dast")
    public List<ScannerResponseBean> getDastScannerRelatedInformation(HttpServletRequest request)
            throws JsonProcessingException, UnknownHostException {
        return getAllSupportedEndPoints.getScannerRelatedEndPointInformation(
                applicationUrl(request));
    }

    /**
     * Serves the SAST ground truth that {@code /scanner/benchmark} grades against, as JSON, so the
     * comparator and the facade's cross-app aggregation can consume it the same way they consume
     * the DAST ground truth from {@code /scanner/dast}.
     *
     * @return the parsed expected issues; cached after the first read
     * @throws IOException if the ground truth cannot be read
     */
    @GetMapping("/scanner/sast")
    public List<ExpectedIssue> getSastScannerRelatedInformation() throws IOException {
        return expectedIssuesProvider.getExpectedIssues();
    }

    /**
     * Builds the externally reachable base URL of the application from the incoming request, so
     * that the URLs handed to a scanner point back at the host it actually called.
     *
     * @param request the incoming request whose scheme, host, port and context path are used
     * @return base URL ending in a slash, e.g. {@code http://localhost:9090/VulnerableApp/}
     */
    private String applicationUrl(HttpServletRequest request) {
        // The deployment's own context path, not a hardcoded one:
        // `server.servlet.context-path` is configurable, so a fixed `/VulnerableApp`
        // describes this deployment only while that default is in force. Empty for a
        // root deployment.
        return request.getScheme() // http or https
                + "://"
                + request.getServerName() // actual hostname/IP
                + FrameworkConstants.COLON
                + request.getServerPort() // actual port
                + request.getContextPath()
                + FrameworkConstants.SLASH;
    }

    /**
     * This Endpoint is used to provide the metadata about the scanner response bean which is useful
     * for mapping naming conventions across applications.
     *
     * @return {@link ScannerMetaResponseBean}
     */
    @GetMapping("/scanner/metadata")
    public ScannerMetaResponseBean getScannerRelatedMetaInformation() {
        return new ScannerMetaResponseBean(
                Arrays.asList(VulnerabilityType.values()),
                Arrays.asList(RequestParameterLocation.values()));
    }

    /**
     * This Endpoint is exposed to help the scanners in finding the Vulnerable EndPoints. Here we
     * are not using any library as we need a very basic sitemap and we don't want to make
     * VulnerableApp heavy.
     *
     * <p>WebSocket levels are left out for the same reason they are left out of {@code
     * /sitemap.html}: a crawler fetches a sitemap entry with a plain HTTP GET, but a WebSocket
     * level is registered only as a handshake endpoint under the {@code /ws/} prefix, so the path a
     * sitemap entry would advertise for it is not mapped at all and returns 404. They stay listed,
     * with their protocol and prefix, in {@code /scanner/dast}.
     *
     * @param request the incoming request, used to resolve scheme, host, port and context path
     * @return XML String which is representing the sitemap format.
     * @throws JsonProcessingException if the endpoint information cannot be processed
     * @throws UnknownHostException declared for API compatibility; the host is read from the
     *     request
     */
    @RequestMapping("/sitemap.xml")
    public String sitemapForPassiveScanners(HttpServletRequest request)
            throws JsonProcessingException, UnknownHostException {
        List<AllEndPointsResponseBean> allEndPoints = allEndPointsJsonResponse();
        // Dynamically resolve host from the incoming request
        String scheme = request.getScheme(); // http or https
        String serverName = request.getServerName(); // actual hostname/IP
        int serverPort = request.getServerPort(); // actual port
        // Same reasoning as the scanner endpoint: the sitemap must advertise URLs inside the
        // context path this instance is actually served under.
        String contextPath = request.getContextPath();

        StringBuilder xmlBuilder =
                new StringBuilder(
                        FrameworkConstants.GENERAL_XML_HEADER
                                + FrameworkConstants.SITEMAP_URLSET_TAG_START);
        for (AllEndPointsResponseBean endPoint : allEndPoints) {
            endPoint.getLevelDescriptionSet().stream()
                    .filter(level -> level.getProtocol() != Protocol.WS)
                    .forEach(
                            level -> {
                                xmlBuilder
                                        .append(FrameworkConstants.SITEMAP_URL_TAG_START)
                                        .append(FrameworkConstants.NEXT_LINE)
                                        .append(FrameworkConstants.SITEMAP_LOC_TAG_START)
                                        .append(FrameworkConstants.NEXT_LINE)
                                        .append(scheme)
                                        .append("://")
                                        .append(serverName)
                                        .append(FrameworkConstants.COLON)
                                        .append(serverPort)
                                        .append(contextPath)
                                        .append(FrameworkConstants.SLASH)
                                        .append(endPoint.getName())
                                        .append(FrameworkConstants.SLASH)
                                        .append(level.getLevel())
                                        .append(FrameworkConstants.NEXT_LINE)
                                        .append(FrameworkConstants.SITEMAP_LOC_TAG_END)
                                        .append(FrameworkConstants.NEXT_LINE)
                                        .append(FrameworkConstants.SITEMAP_URL_TAG_END)
                                        .append(FrameworkConstants.NEXT_LINE);
                            });
        }
        xmlBuilder.append(FrameworkConstants.SITEMAP_URLSET_TAG_END);
        return xmlBuilder.toString();
    }

    /**
     * HTML counterpart of {@code /sitemap.xml} for crawlers like Wapiti that discover endpoints by
     * following {@code <a href>} links and do not parse XML sitemaps. It lists one link per
     * vulnerability level, grouped by vulnerability.
     *
     * <p>The links are root-relative and start with the context path this instance is served under,
     * so a crawler resolves them against the host it actually fetched the page from, even when that
     * is a reverse proxy in front of the application. WebSocket levels are left out because a
     * crawler following a link would only send a plain GET to a handshake URL; they stay listed,
     * with their protocol, in {@code /scanner/dast}.
     *
     * @param request the incoming request, used to resolve the context path
     * @return HTML page linking to every HTTP vulnerability level
     * @throws JsonProcessingException if the endpoint information cannot be processed
     */
    @GetMapping("/sitemap.html")
    public ResponseEntity<String> htmlSitemapForCrawlers(HttpServletRequest request)
            throws JsonProcessingException {
        String contextPath = HtmlUtils.htmlEscape(request.getContextPath());
        StringBuilder htmlBuilder =
                new StringBuilder(FrameworkConstants.SITEMAP_HTML_DOCUMENT_START);
        for (AllEndPointsResponseBean endPoint : allEndPointsJsonResponse()) {
            List<String> levels =
                    endPoint.getLevelDescriptionSet().stream()
                            .filter(level -> level.getProtocol() != Protocol.WS)
                            .map(LevelResponseBean::getLevel)
                            .collect(Collectors.toList());
            if (levels.isEmpty()) {
                continue;
            }
            String name = HtmlUtils.htmlEscape(endPoint.getName());
            htmlBuilder.append("<h2>").append(name).append("</h2>\n<ul>\n");
            for (String level : levels) {
                String escapedLevel = HtmlUtils.htmlEscape(level);
                htmlBuilder
                        .append("<li><a href=\"")
                        .append(contextPath)
                        .append(FrameworkConstants.SLASH)
                        .append(name)
                        .append(FrameworkConstants.SLASH)
                        .append(escapedLevel)
                        .append("\">")
                        .append(name)
                        .append(FrameworkConstants.SLASH)
                        .append(escapedLevel)
                        .append("</a></li>\n");
            }
            htmlBuilder.append("</ul>\n");
        }
        htmlBuilder.append(FrameworkConstants.SITEMAP_HTML_DOCUMENT_END);
        return ResponseEntity.ok()
                .contentType(new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8))
                .body(htmlBuilder.toString());
    }
}
