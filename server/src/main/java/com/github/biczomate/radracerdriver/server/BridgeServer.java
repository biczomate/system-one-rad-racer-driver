package com.github.biczomate.radracerdriver.server;

import com.github.biczomate.radracerdriver.bridge.GameState;
import com.github.biczomate.radracerdriver.driver.Driver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.json.JsonMapper;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;

/**
 * TCP server the emulator bridge connects to: reads one {@link GameState} JSON per line and answers with button presses.
 */
@Slf4j
@RequiredArgsConstructor
public class BridgeServer {
    private static final int READ_TIMEOUT_MILLIS = 3000;

    private final int port;
    private final Driver driver;
    private final JsonMapper jsonMapper;

    public void run() throws IOException {
        try (ServerSocket serverSocket = new ServerSocket(port)) {
            log.info("Listening on port: {}", serverSocket.getLocalPort());
            while (true) {
                log.info("Waiting for connection...");
                try (Socket client = serverSocket.accept();
                     var in = new BufferedReader(new InputStreamReader(client.getInputStream()));
                     var out = new PrintWriter(client.getOutputStream(), true)) {
                    client.setSoTimeout(READ_TIMEOUT_MILLIS);
                    driver.reset();
                    String input;
                    while ((input = in.readLine()) != null) {
                        log.info("Received: {}", input);
                        GameState gameState = jsonMapper.readValue(input, GameState.class);
                        out.println(jsonMapper.writeValueAsString(driver.drive(gameState)));
                    }
                    log.info("Client disconnected");
                } catch (SocketTimeoutException e) {
                    log.info("No input for {} ms, closing connection", READ_TIMEOUT_MILLIS);
                } catch (Exception e) {
                    log.error("Connection error", e);
                }
            }
        }
    }
}
