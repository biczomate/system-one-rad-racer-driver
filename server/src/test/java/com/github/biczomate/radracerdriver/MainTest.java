package com.github.biczomate.radracerdriver;

import org.junit.jupiter.api.Test;
import picocli.CommandLine;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class MainTest {

    private static Main parse(String... args) {
        Main main = new Main();
        new CommandLine(main).parseArgs(args);
        return main;
    }

    @Test
    void flagsInAnyOrder() {
        Main main = parse("--model", "m1", "--port", "5000", "--url", "http://x");
        assertEquals(5000, main.port);
        assertEquals("http://x", main.systemOneUrl);
        assertEquals("m1", main.systemOneModel);
    }

    @Test
    void equalsForm() {
        assertEquals(5000, parse("--port=5000").port);
    }

    @Test
    void defaultsWhenOmitted() {
        assumeTrue(System.getenv("SYSTEMONE_MODEL") == null && System.getenv("SYSTEMONE_BASE_URL") == null);
        Main main = parse();
        assertEquals(0, main.port);
        assertEquals("https://api.typesafe.ai", main.systemOneUrl);
        assertEquals("jev-latest", main.systemOneModel);
    }

    @Test
    void positionalRejected() {
        assertThrows(CommandLine.UnmatchedArgumentException.class, () -> parse("5000"));
    }

    @Test
    void nonNumericPortRejected() {
        assertThrows(CommandLine.ParameterException.class, () -> parse("--port", "abc"));
    }

    @Test
    void missingValueRejected() {
        assertThrows(CommandLine.MissingParameterException.class, () -> parse("--model"));
    }

    @Test
    void helpMentionsApiKeyEnvVar() {
        String usage = new CommandLine(new Main()).getUsageMessage();
        assertTrue(usage.contains("SYSTEMONE_API_KEY"));
    }

    @Test
    void helpExitsZero() {
        assertEquals(0, new CommandLine(new Main()).execute("--help"));
    }
}
