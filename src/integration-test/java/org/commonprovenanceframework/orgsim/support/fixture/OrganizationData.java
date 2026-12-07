package org.commonprovenanceframework.orgsim.support.fixture;

import org.commonprovenanceframework.orgsim.support.WireMockInitializer;

import java.util.UUID;

public record OrganizationData(String id) {

    public static OrganizationData newOrganization() {
        return new OrganizationData(String.format("org-%s", UUID.randomUUID().toString().substring(0, 8)));
    }

    public String storeUrl() {
        return WireMockInitializer.storeUrl(id);
    }

    public String documentsUrl() {
        return String.format("%s/api/v1/organizations/%s/documents", storeUrl(), id);
    }
}
