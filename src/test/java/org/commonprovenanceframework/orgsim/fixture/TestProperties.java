package org.commonprovenanceframework.orgsim.fixture;

import org.commonprovenanceframework.orgsim.config.OrgSimProperties;

import java.nio.file.Path;
import java.util.List;

public final class TestProperties {

    public static final String SIMULATOR_URL = "http://simulator.test";

    private TestProperties() {
    }

    public static OrgSimProperties properties() {
        return properties("./work");
    }

    public static OrgSimProperties propertiesWithWorkDirectory(Path workDirectory) {
        return properties(workDirectory.toString());
    }

    private static OrgSimProperties properties(String workDirectory) {
        return new OrgSimProperties(
                new OrgSimProperties.Generator(150),
                new OrgSimProperties.Issuer("/issuer/certificate.pem", "/issuer/key.pem", List.of("/issuer/chain.pem")),
                workDirectory,
                new OrgSimProperties.Proxy(SIMULATOR_URL));
    }
}
