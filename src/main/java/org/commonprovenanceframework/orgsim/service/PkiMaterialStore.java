package org.commonprovenanceframework.orgsim.service;

import org.commonprovenanceframework.orgsim.config.OrgSimProperties;
import org.commonprovenanceframework.orgsim.domain.ClientCredentials;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.IntStream;

@Component
public class PkiMaterialStore {

    private final Path certificates;
    private final Path keys;

    public PkiMaterialStore(OrgSimProperties properties) {
        Path workDirectory = properties.workDirectory();
        this.certificates = workDirectory.resolve("certificates");
        this.keys = workDirectory.resolve("keys");
    }

    public List<String> writeIntermediateCertificates(String organizationId, List<String> pems) {
        return IntStream.range(0, pems.size())
                .mapToObj(index -> write(pems.get(index),
                        certificates.resolve(String.format("%s-intermediate-%d.pem", organizationId, index))))
                .toList();
    }

    public ClientCredentials writeClientCredentials(String organizationId, String certificatePem, String keyPem) {
        return new ClientCredentials(
                write(certificatePem, certificates.resolve(String.format("%s.pem", organizationId))),
                write(keyPem, keys.resolve(String.format("%s.key", organizationId))));
    }

    private static String write(String pem, Path target) {
        try {
            Files.createDirectories(target.getParent());
            Files.writeString(target, pem, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(String.format("Failed to write %s", target), e);
        }
        return target.toString();
    }
}
