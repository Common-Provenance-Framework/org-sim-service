package org.commonprovenanceframework.orgsim.generator;

import org.commonprovenanceframework.componentsgenerator.core.Commands;
import org.commonprovenanceframework.componentsgenerator.core.GeneratedBundle;
import org.commonprovenanceframework.componentsgenerator.core.LinkSource;
import org.commonprovenanceframework.componentsgenerator.core.StorageEndpoint;
import org.commonprovenanceframework.orgsim.config.OrgSimProperties;
import org.commonprovenanceframework.orgsim.domain.ClientCredentials;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.locks.ReentrantLock;

@Component
public class GeneratorClient {

    private static final Logger log = LoggerFactory.getLogger(GeneratorClient.class);
    private static final int RANDOM_DISTANCE = 0;

    private final OrgSimProperties properties;
    private final ExecutorService executor = Executors.newCachedThreadPool();
    private final ConcurrentHashMap<String, ReentrantLock> organizationLocks = new ConcurrentHashMap<>();

    public GeneratorClient(OrgSimProperties properties) {
        this.properties = properties;
    }

    public ClientCredentials registerWithGeneratedCertificate(
            String storageBaseUrl,
            List<String> issuerCertificates,
            String issuerKey,
            String organizationId) {
        register(storageBaseUrl, issuerCertificates, null, issuerKey, organizationId);
        Path workDirectory = properties.workDirectory();
        return new ClientCredentials(
                workDirectory.resolve("certificates").resolve(String.format("%s.pem", organizationId)).toString(),
                workDirectory.resolve("keys").resolve(String.format("%s.key", organizationId)).toString());
    }

    public void registerWithCertificate(
            String storageBaseUrl,
            List<String> intermediateCertificates,
            String clientCertificate,
            String organizationId) {
        register(storageBaseUrl, intermediateCertificates, clientCertificate, null, organizationId);
    }

    private void register(
            String storageBaseUrl,
            List<String> intermediateCertificates,
            String clientCertificate,
            String intermediateKey,
            String organizationId) {
        run("register-org", organizationId, () -> {
            Commands.RegisterOrganisation(
                    storageBaseUrl,
                    intermediateCertificates.toArray(new String[0]),
                    clientCertificate,
                    intermediateKey,
                    outputFolder(),
                    organizationId);
            return null;
        });
    }

    public List<GeneratedBundle> generateChain(
            StorageEndpoint storage,
            String organizationId,
            String bundleName,
            int length,
            int branching,
            String keyPath) {
        return run("generate-chain", organizationId, () -> Commands.GenerateChain(
                length,
                branching,
                bundleName,
                organizationId,
                storage,
                keyPath,
                null,
                false));
    }

    public GeneratedBundle linkBundle(
            StorageEndpoint storage,
            String organizationId,
            String bundleName,
            int branching,
            String keyPath,
            List<LinkSource> sources) {
        return run("link-bundle", organizationId, () -> Commands.LinkBundle(
                storage,
                organizationId,
                keyPath,
                bundleName,
                branching,
                sources,
                null,
                false));
    }

    public String populateBundle(
            String storageBaseUrl,
            String organizationId,
            String bundleId,
            String connectorId,
            String type,
            String externalId,
            int entityCount,
            String keyPath) {
        return run("populate-bundle", organizationId, () -> Commands.PopulateBundle(
                null,
                storageBaseUrl,
                organizationId,
                keyPath,
                bundleId,
                connectorId,
                RANDOM_DISTANCE,
                RANDOM_DISTANCE,
                entityCount,
                type,
                externalId,
                null,
                false));
    }

    private Path workDir() {
        Path workDir = properties.workDirectory();
        try {
            Files.createDirectories(workDir);
        } catch (IOException e) {
            throw new UncheckedIOException(String.format("Failed to create work directory %s", workDir), e);
        }
        return workDir;
    }

    private <T> T run(String operation, String organizationId, Callable<T> action) {
        long timeoutSeconds = properties.generator().timeoutSeconds();
        ReentrantLock lock = organizationLocks.computeIfAbsent(organizationId, id -> new ReentrantLock());
        lock.lock();
        try {
            log.info("Running generator '{}' for organization '{}'", operation, organizationId);
            Future<T> future = executor.submit(action);
            try {
                return future.get(timeoutSeconds, TimeUnit.SECONDS);
            } catch (TimeoutException e) {
                future.cancel(true);
                throw new GeneratorExecutionException(operation,
                        String.format("Generator '%s' timed out after %ds", operation, timeoutSeconds), e, true);
            } catch (InterruptedException e) {
                future.cancel(true);
                Thread.currentThread().interrupt();
                throw new GeneratorExecutionException(operation,
                        String.format("Generator '%s' was interrupted", operation), e, false);
            } catch (ExecutionException e) {
                Throwable cause = e.getCause() == null ? e : e.getCause();
                throw new GeneratorExecutionException(operation,
                        String.format("Generator '%s' failed: %s", operation, rootMessage(cause)), cause, false);
            }
        } finally {
            lock.unlock();
        }
    }

    private String outputFolder() {
        return String.format("%s/", workDir().toString().replace('\\', '/'));
    }

    private String rootMessage(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
        }
        String message = current.getMessage();
        return message == null || message.isBlank() ? current.getClass().getSimpleName() : message;
    }
}
