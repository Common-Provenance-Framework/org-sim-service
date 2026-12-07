package org.commonprovenanceframework.orgsim.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.commonprovenanceframework.orgsim.fixture.Requests.chainOf;

import org.commonprovenanceframework.orgsim.recording.SubmissionRecorder;
import org.commonprovenanceframework.orgsim.rest.dto.GenerateChainResponse;
import org.commonprovenanceframework.orgsim.rest.dto.GeneratedBundleView;
import org.commonprovenanceframework.orgsim.support.fixture.OrganizationData;
import org.commonprovenanceframework.orgsim.support.orgsim.OrgSimClient;
import org.commonprovenanceframework.orgsim.support.store.StoreStub;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.client.assertj.RestTestClientResponse;

import java.util.Arrays;
import java.util.stream.Collectors;

public class IntegrationTestData {

    private final OrgSimClient orgSim;
    private final StoreStub store;
    private final SubmissionRecorder recorder;

    public IntegrationTestData(OrgSimClient orgSim, StoreStub store, SubmissionRecorder recorder) {
        this.orgSim = orgSim;
        this.store = store;
        this.recorder = recorder;
    }

    public OrganizationData registeredOrganization() {
        OrganizationData organization = OrganizationData.newOrganization();
        store.acceptsRegistrations();
        assertThat(orgSim.register(organization)).hasStatus(HttpStatus.CREATED);
        return organization;
    }

    public GeneratedBundleView generatedBundleOf(OrganizationData organization) {
        store.acceptsUploads();
        RestTestClientResponse generated = orgSim.generateChain(organization, chainOf(1));
        assertThat(generated).hasStatusOk();
        return OrgSimClient.bodyOf(generated, GenerateChainResponse.class).bundles().getFirst();
    }

    public String recordingFor(OrganizationData... organizations) {
        return recorder.open(Arrays.stream(organizations)
                .collect(Collectors.toMap(OrganizationData::id, OrganizationData::storeUrl)));
    }
}
