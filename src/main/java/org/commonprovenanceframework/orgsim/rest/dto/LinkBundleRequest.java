package org.commonprovenanceframework.orgsim.rest.dto;

import java.util.List;

public record LinkBundleRequest(
        String bundleName,
        Integer branching,
        List<Source> sources
) {

    public int branchingOrDefault() {
        return branching == null || branching < 1 ? 1 : branching;
    }

    public record Source(
            String organizationId,
            String bundleId,
            String connectorId,
            String versionBundleId
    ) {

        public String versionBundleIdOrDefault() {
            return versionBundleId == null || versionBundleId.isBlank() ? bundleId : versionBundleId;
        }
    }
}
