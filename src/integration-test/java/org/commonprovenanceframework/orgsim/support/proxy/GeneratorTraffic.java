package org.commonprovenanceframework.orgsim.support.proxy;

import org.commonprovenanceframework.orgsim.recording.StoreRecordingProxy;
import org.commonprovenanceframework.orgsim.support.fixture.DocumentData;
import org.commonprovenanceframework.orgsim.support.fixture.OrganizationData;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.assertj.RestTestClientResponse;

public class GeneratorTraffic {

    private final RestTestClient client;

    public GeneratorTraffic(RestTestClient client) {
        this.client = client;
    }

    public RestTestClientResponse uploadDocument(String recordingId, OrganizationData organization,
            DocumentData document) {
        return RestTestClientResponse.from(client.post().uri(documentsPath(recordingId, organization))
                .contentType(MediaType.APPLICATION_JSON).body(document.form()).exchange());
    }

    public RestTestClientResponse getDocument(String recordingId, OrganizationData organization,
            DocumentData document) {
        return RestTestClientResponse.from(client.get()
                .uri(String.format("%s/%s", documentsPath(recordingId, organization), document.bundleId()))
                .exchange());
    }

    private static String documentsPath(String recordingId, OrganizationData organization) {
        return String.format("%s/%s/%s/api/v1/organizations/%s/documents",
                StoreRecordingProxy.PATH, recordingId, organization.id(), organization.id());
    }
}
