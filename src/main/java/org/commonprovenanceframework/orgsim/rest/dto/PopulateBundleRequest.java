package org.commonprovenanceframework.orgsim.rest.dto;

public record PopulateBundleRequest(
        String bundleId,
        String connectorId,
        String type,
        String externalId,
        Integer entityCount
) {
}
