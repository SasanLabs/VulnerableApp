/*
 * Copyright 2026 SasanLabs
 * SPDX-License-Identifier: Apache-2.0
 */

package org.sasanlabs.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.fasterxml.jackson.databind.JsonNode;
import java.net.URI;
import java.net.http.WebSocket;
import java.net.http.WebSocketHandshakeException;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** WebSocket handshakes and messages through the facade, which has to forward the upgrade. */
class FacadeWebSocketIntegrationTest {

    private static final String LEVELS = "/VulnerableApp/ws/WebSocketVulnerability/";

    @BeforeAll
    static void waitForStack() throws InterruptedException {
        Facade.waitUntilReady();
    }

    /** Every WebSocket level in the ground truth, so a new level is covered without a change. */
    static List<String> webSocketPaths() throws Exception {
        JsonNode groundTruth = Facade.getJson("/scanner/dast").path("VulnerableApp");
        return StreamSupport.stream(groundTruth.spliterator(), false)
                .filter(entry -> "WS".equals(entry.path("protocol").asText()))
                .map(entry -> URI.create(entry.path("url").asText()).getPath())
                .toList();
    }

    @ParameterizedTest
    @MethodSource("webSocketPaths")
    void handshake_reachesEveryWebSocketLevel(String path) throws Exception {
        WebSocket webSocket =
                Facade.openWebSocket(path, Facade.URL, new WebSocket.Listener() {})
                        .get(Facade.TIMEOUT.toSeconds(), TimeUnit.SECONDS);

        assertThat(webSocket.isInputClosed()).isFalse();
        webSocket.abort();
    }

    @Test
    void message_getsTheReplyOfTheLevel() throws Exception {
        CompletableFuture<String> reply = new CompletableFuture<>();
        WebSocket webSocket =
                Facade.openWebSocket(LEVELS + "LEVEL_1", Facade.URL, new ReplyListener(reply))
                        .get(Facade.TIMEOUT.toSeconds(), TimeUnit.SECONDS);

        webSocket.sendText("{\"action\":\"GET_CONVERSATION\",\"agentId\":2}", true);

        assertThat(reply.get(Facade.TIMEOUT.toSeconds(), TimeUnit.SECONDS))
                .contains("\"agentId\":2", "My order has not arrived yet.");
        webSocket.abort();
    }

    /** The secure level compares Origin with the Host header, which the facade has to pass on. */
    @Test
    void handshake_fromAnotherOrigin_isRejectedByTheSecureLevel() {
        Throwable failure =
                catchThrowable(
                        () ->
                                Facade.openWebSocket(
                                                LEVELS + "LEVEL_5",
                                                "http://other-origin.example",
                                                new WebSocket.Listener() {})
                                        .get(Facade.TIMEOUT.toSeconds(), TimeUnit.SECONDS));

        assertThat(failure).hasCauseInstanceOf(WebSocketHandshakeException.class);
        WebSocketHandshakeException cause = (WebSocketHandshakeException) failure.getCause();
        assertThat(cause.getResponse().statusCode()).isEqualTo(403);
    }

    /** Completes the reply with the first whole text message. */
    private static final class ReplyListener implements WebSocket.Listener {

        private final StringBuilder text = new StringBuilder();
        private final CompletableFuture<String> reply;

        private ReplyListener(CompletableFuture<String> reply) {
            this.reply = reply;
        }

        @Override
        public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            text.append(data);
            if (last) {
                reply.complete(text.toString());
            }
            webSocket.request(1);
            return null;
        }

        @Override
        public void onError(WebSocket webSocket, Throwable error) {
            reply.completeExceptionally(error);
        }
    }
}
