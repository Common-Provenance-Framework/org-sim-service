package org.commonprovenanceframework.orgsim.support.store;

import java.util.List;

public record StoreRegistration(
        String id,
        String clientCertificate,
        List<String> intermediateCertificates
) {
}
