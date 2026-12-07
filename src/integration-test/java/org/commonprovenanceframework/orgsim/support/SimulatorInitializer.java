package org.commonprovenanceframework.orgsim.support;

import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.ServerSocket;
import java.nio.file.Files;

public class SimulatorInitializer implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    @Override
    public void initialize(ConfigurableApplicationContext context) {
        TestPropertyValues.of(
                String.format("server.port=%d", freePort()),
                String.format("orgsim.work-dir=%s", workDirectory()))
                .applyTo(context.getEnvironment());
    }

    private static int freePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to find a free port for the simulator", e);
        }
    }

    private static String workDirectory() {
        try {
            return Files.createTempDirectory("orgsim-it-").toString();
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to create the simulator's work directory", e);
        }
    }
}
