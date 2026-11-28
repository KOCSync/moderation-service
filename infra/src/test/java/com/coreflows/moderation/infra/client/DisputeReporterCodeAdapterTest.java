package com.coreflows.moderation.infra.client;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class DisputeReporterCodeAdapterTest {

    private static final String SECRET = "test-internal-secret";
    private HttpServer server;
    private DisputeReporterCodeAdapter adapter;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.start();
        String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
        adapter = new DisputeReporterCodeAdapter(baseUrl, SECRET, baseUrl, SECRET, baseUrl, SECRET);
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void findCodeByUserId_readsExistingKocProfileResponse() {
        UUID userId = UUID.randomUUID();
        respond("/api/v1/internal/koc-profiles/by-user-id/" + userId,
                "{\"kocId\":\"" + UUID.randomUUID() + "\",\"code\":\"KOC000123\"}");

        assertThat(adapter.findCodeByUserId(userId)).contains("KOC000123");
    }

    @Test
    void findCodeByUserId_resolvesLinkedBusinessProfileWhenThereIsNoKocProfile() {
        UUID userId = UUID.randomUUID();
        UUID profileId = UUID.randomUUID();
        respond("/api/v1/internal/users/" + userId + "/business-profile",
                "{\"businessProfileId\":\"" + profileId + "\"}");
        respond("/api/v1/internal/businesses/" + profileId + "/code", "{\"code\":\"BSN000456\"}");

        assertThat(adapter.findCodeByUserId(userId)).contains("BSN000456");
    }

    private void respond(String path, String json) {
        server.createContext(path, exchange -> {
            try (exchange) {
                if (!SECRET.equals(exchange.getRequestHeaders().getFirst("X-Internal-Secret"))) {
                    exchange.sendResponseHeaders(403, -1);
                    return;
                }
                byte[] body = json.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
            }
        });
    }
}
