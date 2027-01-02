/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.sasanlabs.beans.AllEndPointsResponseBean;
import org.sasanlabs.beans.LevelResponseBean;
import org.sasanlabs.benchmark.service.IExpectedIssuesProvider;
import org.sasanlabs.internal.utility.Protocol;
import org.sasanlabs.service.IEndPointsInformationProvider;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * Covers which levels {@code /sitemap.xml} lists. A sitemap entry is fetched by a crawler with a
 * plain HTTP GET, but a WebSocket level is registered only as a handshake endpoint under the {@code
 * /ws/} prefix, so the plain path the sitemap would advertise for it is not mapped at all and
 * returns 404. Those levels therefore must not be listed, mirroring {@code /sitemap.html}.
 */
@ExtendWith(MockitoExtension.class)
class VulnerableAppRestControllerXmlSitemapTest {

    private static final String CONTEXT_PATH = "/VulnerableApp";

    @Mock private IEndPointsInformationProvider endPointsInformationProvider;

    @Mock private IExpectedIssuesProvider expectedIssuesProvider;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc =
                MockMvcBuilders.standaloneSetup(
                                new VulnerableAppRestController(
                                        endPointsInformationProvider, expectedIssuesProvider))
                        .build();
    }

    @Test
    void webSocketLevelsAreNotListed() throws Exception {
        when(endPointsInformationProvider.getSupportedEndPoints())
                .thenReturn(
                        Arrays.asList(
                                endPoint(
                                        "SQLInjection",
                                        level("LEVEL_1", Protocol.HTTP),
                                        level("LEVEL_2", Protocol.WS)),
                                endPoint("WebSocketVulnerability", level("LEVEL_1", Protocol.WS))));

        String sitemap = servedSitemap();

        assertThat(sitemap)
                .contains("<loc>")
                .contains("http://localhost:80" + CONTEXT_PATH + "/SQLInjection/LEVEL_1")
                .doesNotContain("SQLInjection/LEVEL_2")
                .doesNotContain("WebSocketVulnerability");
    }

    /**
     * The level fixtures elsewhere in these tests carry no protocol, and a level missing one has
     * always been listed. Pins that the WebSocket filter excludes exactly {@link Protocol#WS}
     * rather than keeping only {@link Protocol#HTTP}.
     */
    @Test
    void levelsWithoutAProtocolStayListed() throws Exception {
        when(endPointsInformationProvider.getSupportedEndPoints())
                .thenReturn(
                        Collections.singletonList(
                                endPoint("SQLInjection", level("LEVEL_1", null))));

        assertThat(servedSitemap())
                .contains("http://localhost:80" + CONTEXT_PATH + "/SQLInjection/LEVEL_1");
    }

    private String servedSitemap() throws Exception {
        return mockMvc.perform(get(CONTEXT_PATH + "/sitemap.xml").contextPath(CONTEXT_PATH))
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    private static LevelResponseBean level(String name, Protocol protocol) {
        LevelResponseBean level = new LevelResponseBean();
        level.setLevel(name);
        level.setProtocol(protocol);
        return level;
    }

    private static AllEndPointsResponseBean endPoint(String name, LevelResponseBean... levels) {
        Set<LevelResponseBean> levelSet = new LinkedHashSet<>(Arrays.asList(levels));
        AllEndPointsResponseBean endPoint = new AllEndPointsResponseBean();
        endPoint.setName(name);
        endPoint.setLevelDescriptionSet(levelSet);
        return endPoint;
    }
}
