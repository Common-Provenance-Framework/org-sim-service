package org.commonprovenanceframework.orgsim.recording;

import org.commonprovenanceframework.componentsgenerator.core.StorageEndpoint;
import org.commonprovenanceframework.orgsim.domain.SimulatedOrganization;

public record RecordingSession(String recordingId, String proxyBaseUrl) {

    public String baseUrl(String organizationId) {
        return String.format("%s%s/%s/%s", proxyBaseUrl, StoreRecordingProxy.PATH, recordingId, organizationId);
    }

    public StorageEndpoint storage(SimulatedOrganization organization) {
        return new StorageEndpoint(baseUrl(organization.organizationId()), organization.storage().namespaceUrl());
    }
}
