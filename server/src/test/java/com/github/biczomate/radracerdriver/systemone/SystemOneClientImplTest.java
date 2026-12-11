package com.github.biczomate.radracerdriver.systemone;

import com.github.biczomate.radracerdriver.systemone.request.ChoiceQuestion;
import com.github.biczomate.radracerdriver.systemone.request.NoulQuestion;
import com.github.biczomate.radracerdriver.systemone.request.SystemOneRequest;
import com.github.biczomate.radracerdriver.systemone.response.ChoiceAnswer;
import com.github.biczomate.radracerdriver.systemone.response.NoulAnswer;
import com.github.biczomate.radracerdriver.systemone.response.ScoreAnswer;
import com.github.biczomate.radracerdriver.systemone.response.SystemOneResponse;
import com.sun.net.httpserver.HttpServer;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class SystemOneClientImplTest {
    private static final String RESPONSE = """
            {
              "model": "llama3.2",
              "answers": {
                "steer": {"type": "choice", "choice": "left", "probabilities": {"left": 0.7, "right": 0.3}, "confidence": 0.4},
                "danger": {"type": "score", "score": 1.5, "legend": {"0": "safe", "1": "risky", "2": "deadly"}, "probabilities": {"0": 0.1, "1": 0.3, "2": 0.6}, "confidence": 0.5},
                "crash": {"type": "noul", "noul": 0.2}
              },
              "usage": {"input_tokens": 12, "output_tokens": 3}
            }
            """;

    private HttpServer server;
    private final AtomicReference<String> receivedPath = new AtomicReference<>();
    private final AtomicReference<String> receivedBody = new AtomicReference<>();
    private final AtomicReference<String> receivedAuth = new AtomicReference<>();
    private volatile int status = 200;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            receivedPath.set(exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath());
            receivedAuth.set(exchange.getRequestHeaders().getFirst("Authorization"));
            receivedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] body = (status == 200 ? RESPONSE : "boom").getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    private SystemOneClientImpl client() {
        return client(null);
    }

    private SystemOneClientImpl client(@Nullable String apiKey) {
        return new SystemOneClientImpl(HttpClients.createDefault(), "http://127.0.0.1:" + server.getAddress().getPort() + "/", apiKey, JsonMapper.builder().build());
    }

    private static SystemOneRequest request() {
        return SystemOneRequest.builder()
                .model("llama3.2")
                .state("speed", 120)
                .question("steer", ChoiceQuestion.builder()
                        .instructions("Where to steer?")
                        .criterion("left", "go left")
                        .criterion("right", "go right")
                        .build())
                .question("crash", new NoulQuestion("Will we crash?"))
                .build();
    }

    @Test
    void postsRequestAndParsesAnswers() throws IOException {
        SystemOneResponse response;
        try (var client = client()) {
            response = client.ask(request());
        }

        assertEquals("POST /v1/systemone", receivedPath.get());
        assertTrue(receivedBody.get().contains("\"type\":\"choice\""), receivedBody.get());
        assertTrue(receivedBody.get().contains("\"type\":\"noul\""), receivedBody.get());

        assertEquals("llama3.2", response.model());
        var steer = assertInstanceOf(ChoiceAnswer.class, response.answers().get("steer"));
        assertEquals("left", steer.choice());
        var danger = assertInstanceOf(ScoreAnswer.class, response.answers().get("danger"));
        assertEquals("deadly", danger.legend().get(2));
        var crash = assertInstanceOf(NoulAnswer.class, response.answers().get("crash"));
        assertEquals(0.2, crash.noul());
        assertEquals(12, response.usage().inputTokens());
        assertEquals(3, response.usage().outputTokens());
    }

    @Test
    void errorStatusThrows() throws IOException {
        status = 500;
        try (var client = client()) {
            var e = assertThrows(IOException.class, () -> client.ask(request()));
            assertTrue(e.getMessage().contains("500"), e.getMessage());
        }
    }

    @Test
    void sendsBearerHeaderWhenApiKeySet() throws IOException {
        try (var c = client("secret-123")) {
            c.ask(request());
        }
        assertEquals("Bearer secret-123", receivedAuth.get());
    }

    @Test
    void trimsApiKey() throws IOException {
        try (var c = client("  secret-123\n")) {
            c.ask(request());
        }
        assertEquals("Bearer secret-123", receivedAuth.get());
    }

    @Test
    void sendsNoAuthHeaderWithoutApiKey() throws IOException {
        try (var c = client(null)) {
            c.ask(request());
        }
        assertNull(receivedAuth.get());
    }

    @Test
    void sendsNoAuthHeaderForBlankApiKey() throws IOException {
        try (var c = client("   ")) {
            c.ask(request());
        }
        assertNull(receivedAuth.get());
    }
}
