package org.commonprovenanceframework.orgsim.rest.dto;

import java.util.List;

public record RegisterOrganizationRequest(
        String organizationId,
        String storageBaseUrl,
        List<String> intermediateCertificates,
        String clientCertificate,
        String clientKey
) {
}
