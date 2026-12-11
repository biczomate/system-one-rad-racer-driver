package com.github.biczomate.radracerdriver;

import com.github.biczomate.radracerdriver.driver.Driver;
import com.github.biczomate.radracerdriver.server.BridgeServer;
import com.github.biczomate.radracerdriver.systemone.SystemOneClient;
import com.github.biczomate.radracerdriver.systemone.SystemOneClientImpl;
import lombok.extern.slf4j.Slf4j;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import tools.jackson.databind.json.JsonMapper;

import java.util.concurrent.Callable;

@Slf4j
@Command(name = "system-one-rad-racer-driver", mixinStandardHelpOptions = true,
        description = "Server for FCEUX custom script that drives Rad Racer game on emulator using a System One model.",
        footerHeading = "%nEnvironment:%n",
        footer = {
                "  SYSTEMONE_API_KEY          API key for System One, sent as",
                "                             'Authorization: Bearer <key>'. Optional;",
                "                             if unset or blank, no header is sent.",
                "                             Environment only (no flag), to keep it out",
                "                             of shell history and process listings."
        })
public class Main implements Callable<Integer> {

    @Option(names = "--port", defaultValue = "0",
            description = "Port to listen on (0 = random). Default: ${DEFAULT-VALUE}.")
    int port;

    @Option(names = "--url", defaultValue = "${env:SYSTEMONE_BASE_URL:-https://api.typesafe.ai}",
            description = "System One base URL (env SYSTEMONE_BASE_URL). Default: ${DEFAULT-VALUE}.")
    String systemOneUrl;

    @Option(names = "--model", defaultValue = "${env:SYSTEMONE_MODEL:-jev-latest}",
            description = "System One model (env SYSTEMONE_MODEL). Default: ${DEFAULT-VALUE}.")
    String systemOneModel;

    static void main(String[] args) {
        System.exit(new CommandLine(new Main()).execute(args));
    }

    @Override
    public Integer call() {
        JsonMapper jsonMapper = JsonMapper.builder().build();

        try (SystemOneClient systemOneClient = createSystemOneClient(systemOneUrl, jsonMapper)) {
            log.info("Using model {}", systemOneModel);
            new BridgeServer(port, new Driver(systemOneClient, systemOneModel), jsonMapper).run();
            return 0;
        } catch (Exception e) {
            log.error("Server error", e);
            return 1;
        }
    }

    private static SystemOneClient createSystemOneClient(String baseUrl, JsonMapper jsonMapper) {
        log.info("Using System One endpoint at {}", baseUrl);
        String apiKey = System.getenv("SYSTEMONE_API_KEY");
        log.info("API key: {}", apiKey == null || apiKey.isBlank() ? "not set" : "set");
        return new SystemOneClientImpl(HttpClients.createDefault(), baseUrl, apiKey, jsonMapper);
    }
}
