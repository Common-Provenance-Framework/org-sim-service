package org.commonprovenanceframework.orgsim.domain;

import org.commonprovenanceframework.componentsgenerator.core.StorageEndpoint;

public record SimulatedOrganization(
        String organizationId,
        StorageEndpoint storage,
        String keyPath
) {
}
