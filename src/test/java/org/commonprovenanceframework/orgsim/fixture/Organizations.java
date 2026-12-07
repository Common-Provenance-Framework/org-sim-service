package org.commonprovenanceframework.orgsim.fixture;

import org.commonprovenanceframework.componentsgenerator.core.StorageEndpoint;
import org.commonprovenanceframework.orgsim.domain.SimulatedOrganization;

public final class Organizations {

    public static final String ORG_A = "org-a";
    public static final String ORG_B = "org-b";

    private Organizations() {
    }

    public static SimulatedOrganization organization(String organizationId) {
        return new SimulatedOrganization(organizationId, StorageEndpoint.of(storeUrlOf(organizationId)),
                String.format("/keys/%s.key", organizationId));
    }

    public static String storeUrlOf(String organizationId) {
        return String.format("http://store.%s", organizationId);
    }
}
