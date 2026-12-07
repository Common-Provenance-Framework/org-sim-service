package org.commonprovenanceframework.orgsim.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

@ConfigurationProperties(prefix = "orgsim")
public record OrgSimProperties(
        Generator generator,
        @DefaultValue Issuer issuer,
        @DefaultValue("./work") String workDir,
        Proxy proxy
) {

    public Path workDirectory() {
        return Path.of(workDir).toAbsolutePath().normalize();
    }

    public record Generator(
            @DefaultValue("150") long timeoutSeconds
    ) {
    }

    public record Issuer(
            String certificate,
            String key,
            List<String> chain
    ) {

        public Issuer {
            if (certificate == null || certificate.isBlank()) {
                throw new IllegalArgumentException("orgsim.issuer.certificate must be set.");
            }
            if (key == null || key.isBlank()) {
                throw new IllegalArgumentException("orgsim.issuer.key must be set.");
            }
            chain = chain == null ? List.of() : List.copyOf(chain);
        }

        public List<String> certificates() {
            return Stream.concat(Stream.of(certificate), chain.stream()).toList();
        }
    }

    public record Proxy(
            String baseUrl
    ) {
    }
}
