/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.net.http.WebSocket;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Client for the public entry point of the running stack. It only knows the facade's URL, so a test
 * cannot reach an application without going through the proxy.
 */
final class Facade {

    static final String URL = System.getProperty("facade.url", "http://localhost");

    /** The applications in docker-compose.without_llm.yml, by the path the facade gives them. */
    static final List<String> APPLICATIONS =
            List.of("VulnerableApp", "VulnerableApp-jsp", "VulnerableApp-php");

    static final Duration TIMEOUT = Duration.ofSeconds(20);

    private static final Duration STARTUP_TIMEOUT = Duration.ofMinutes(3);
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final HttpClient CLIENT =
            HttpClient.newBuilder().connectTimeout(TIMEOUT).build();

    private Facade() {}

    static HttpResponse<String> get(String path) throws IOException, InterruptedException {
        HttpRequest request =
                HttpRequest.newBuilder(URI.create(URL + path)).timeout(TIMEOUT).GET().build();
        return CLIENT.send(request, BodyHandlers.ofString());
    }

    static JsonNode getJson(String path) throws IOException, InterruptedException {
        HttpResponse<String> response = get(path);
        if (response.statusCode() != 200) {
            throw new IOException(path + " answered with status " + response.statusCode());
        }
        return MAPPER.readTree(response.body());
    }

    /** Opens a WebSocket as a page served from the given origin would. */
    static CompletableFuture<WebSocket> openWebSocket(
            String path, String origin, WebSocket.Listener listener) {
        return CLIENT.newWebSocketBuilder()
                .connectTimeout(TIMEOUT)
                .header("Origin", origin)
                .buildAsync(URI.create(URL.replaceFirst("^http", "ws") + path), listener);
    }

    /** Waits until every application answers through the facade. */
    static void waitUntilReady() throws InterruptedException {
        Instant deadline = Instant.now().plus(STARTUP_TIMEOUT);
        for (String application : APPLICATIONS) {
            String path = "/" + application + "/VulnerabilityDefinitions";
            String problem = findProblem(path);
            while (problem != null) {
                if (Instant.now().isAfter(deadline)) {
                    throw new IllegalStateException(
                            URL + path + " was not ready in time: " + problem);
                }
                Thread.sleep(1000);
                problem = findProblem(path);
            }
        }
    }

    /** Returns null when the path answers with 200, and the reason otherwise. */
    private static String findProblem(String path) throws InterruptedException {
        try {
            int status = get(path).statusCode();
            return status == 200 ? null : "status " + status;
        } catch (IOException e) {
            return e.toString();
        }
    }
}
