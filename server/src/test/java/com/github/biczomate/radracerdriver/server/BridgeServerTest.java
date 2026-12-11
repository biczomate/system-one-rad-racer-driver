package com.github.biczomate.radracerdriver.server;

import com.github.biczomate.radracerdriver.bridge.BridgeResponse;
import com.github.biczomate.radracerdriver.driver.Driver;
import com.github.biczomate.radracerdriver.systemone.SystemOneClient;
import com.github.biczomate.radracerdriver.systemone.request.SystemOneRequest;
import com.github.biczomate.radracerdriver.systemone.response.Answer;
import com.github.biczomate.radracerdriver.systemone.response.ChoiceAnswer;
import com.github.biczomate.radracerdriver.systemone.response.SystemOneResponse;
import com.github.biczomate.radracerdriver.systemone.response.Usage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import tools.jackson.databind.json.JsonMapper;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.ConnectException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(10)
class BridgeServerTest {
    private static final JsonMapper JSON_MAPPER = JsonMapper.builder().build();
    private static final String STATE_LINE = "{\"frame\":1,\"pos\":0,\"speed\":100,\"score\":5,"
            + "\"lanes\":[{\"dist\":0,\"y\":null},{\"dist\":50,\"y\":80},{\"dist\":0,\"y\":null}]}";

    private final List<SystemOneRequest> requests = new CopyOnWriteArrayList<>();
    private int port;

    @BeforeEach
    void startServer() throws Exception {
        try (var probe = new ServerSocket(0)) {
            port = probe.getLocalPort();
        }
        var driver = new Driver(new SystemOneClient() {
            @Override
            public SystemOneResponse ask(SystemOneRequest request) {
                requests.add(request);
                Map<String, Answer> answers = Map.of(
                        "steer", new ChoiceAnswer("left", Map.of(), 1.0),
                        "gas", new ChoiceAnswer("gas", Map.of(), 1.0));
                return new SystemOneResponse("m", answers, new Usage(0, 0));
            }

            @Override
            public void close() {
            }
        }, "test-model");
        var thread = new Thread(() -> {
            try {
                new BridgeServer(port, driver, JSON_MAPPER).run();
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }, "bridge-server-test");
        thread.setDaemon(true);
        thread.start();
        awaitListening();
    }

    @Test
    void answersEachLineWithButtons() throws IOException {
        try (var conn = new Connection(port)) {
            for (int i = 0; i < 3; i++) {
                BridgeResponse response = JSON_MAPPER.readValue(conn.send(STATE_LINE), BridgeResponse.class);
                assertEquals(new BridgeResponse(true, false, true, false), response);
            }
        }
        assertEquals(3, requests.size());
        assertEquals("test-model", requests.getFirst().model());
        assertEquals("a car far ahead", requests.getFirst().state().get("aheadOfYou"));
    }

    @Test
    void acceptsNewConnectionAfterClientDisconnects() throws IOException {
        try (var conn = new Connection(port)) {
            assertNotNull(conn.send(STATE_LINE));
        }
        try (var conn = new Connection(port)) {
            assertNotNull(conn.send(STATE_LINE));
        }
        assertEquals(2, requests.size());
    }

    @Test
    void closesConnectionOnMalformedLineAndKeepsServing() throws IOException {
        try (var conn = new Connection(port)) {
            assertNull(conn.send("not json"), "connection should be closed without an answer");
        }
        try (var conn = new Connection(port)) {
            assertNotNull(conn.send(STATE_LINE));
        }
        assertEquals(1, requests.size());
    }

    @Test
    void driftCarriesAcrossLinesOfOneConnection() throws IOException {
        try (var conn = new Connection(port)) {
            assertNotNull(conn.send(stateLine(1, 0)));
            assertNotNull(conn.send(stateLine(2, 0)));
            assertNotNull(conn.send(stateLine(3, 10)));
        }
        assertEquals("sliding right while you steer left", requests.getLast().state().get("drift"));
    }

    @Test
    void driftIsForgottenOnNewConnection() throws IOException {
        try (var conn = new Connection(port)) {
            assertNotNull(conn.send(stateLine(1, 0)));
            assertNotNull(conn.send(stateLine(2, 0)));
        }
        try (var conn = new Connection(port)) {
            assertNotNull(conn.send(stateLine(3, 10)));
        }
        assertEquals("none", requests.getLast().state().get("drift"));
    }

    private static String stateLine(long frame, int pos) {
        return "{\"frame\":" + frame + ",\"pos\":" + pos + ",\"speed\":100,\"score\":5,"
                + "\"lanes\":[{\"dist\":0},{\"dist\":0},{\"dist\":0}]}";
    }

    private void awaitListening() throws InterruptedException {
        for (int i = 0; i < 100; i++) {
            try (var ignored = new Socket("127.0.0.1", port)) {
                return;
            } catch (ConnectException e) {
                Thread.sleep(20);
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }
        fail("server did not start listening on port " + port);
    }

    private static final class Connection implements AutoCloseable {
        private final Socket socket;
        private final PrintWriter out;
        private final BufferedReader in;

        Connection(int port) throws IOException {
            socket = new Socket("127.0.0.1", port);
            out = new PrintWriter(socket.getOutputStream(), true);
            in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
        }

        String send(String line) throws IOException {
            out.println(line);
            return in.readLine();
        }

        @Override
        public void close() throws IOException {
            socket.close();
        }
    }
}
