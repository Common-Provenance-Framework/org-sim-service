package org.commonprovenanceframework.orgsim.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.commonprovenanceframework.orgsim.support.fixture.OrganizationData.newOrganization;
import static org.commonprovenanceframework.orgsim.fixture.Requests.chainNamed;
import static org.commonprovenanceframework.orgsim.fixture.Requests.chainOf;
import static org.commonprovenanceframework.orgsim.fixture.Requests.link;

import org.commonprovenanceframework.orgsim.fixture.StoreAnswers;
import org.commonprovenanceframework.orgsim.recording.Submission;
import org.commonprovenanceframework.orgsim.rest.dto.ApiError;
import org.commonprovenanceframework.orgsim.rest.dto.GenerateChainResponse;
import org.commonprovenanceframework.orgsim.rest.dto.GeneratedBundleView;
import org.commonprovenanceframework.orgsim.rest.dto.LinkBundleRequest;
import org.commonprovenanceframework.orgsim.rest.dto.LinkBundleResponse;
import org.commonprovenanceframework.orgsim.store.DocumentForm;
import org.commonprovenanceframework.orgsim.support.IntegrationTest;
import org.commonprovenanceframework.orgsim.support.IntegrationTestData;
import org.commonprovenanceframework.orgsim.support.fixture.OrganizationData;
import org.commonprovenanceframework.orgsim.support.orgsim.OrgSimClient;
import org.commonprovenanceframework.orgsim.support.store.StoreStub;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;

@IntegrationTest
class ProvenanceIT {

    @Autowired
    private OrgSimClient orgSim;

    @Autowired
    private StoreStub store;

    @Autowired
    private IntegrationTestData testData;

    @Test
    void chainGeneration_storeAccepts_uploadsThroughProxyAndReturnsSubmissions() {
        OrganizationData organization = testData.registeredOrganization();
        store.acceptsUploads();

        var generated = orgSim.generateChain(organization, chainOf(2));

        assertThat(generated).hasStatusOk()
                .bodyJson().convertTo(GenerateChainResponse.class).satisfies(chain -> {
                    assertThat(chain.bundles()).hasSize(2);
                    assertThat(chain.submissions()).extracting(ProvenanceIT::uploadedDocument)
                            .containsExactlyElementsOf(store.uploadsOf(organization));
                    assertThat(chain.submissions()).allSatisfy(submission -> {
                        assertThat(submission.target()).isEqualTo(organization.documentsUrl());
                        assertThat(submission.status()).isEqualTo(201);
                        assertThat(submission.responseBody()).isEqualTo(StoreAnswers.ACCEPTED);
                    });
                });
    }

    @Test
    void chainGeneration_storeRejects_returnsBadGatewayWithRejectedSubmission() {
        OrganizationData organization = testData.registeredOrganization();
        store.rejectsUploads();

        var rejected = orgSim.generateChain(organization, chainOf(2));

        assertThat(rejected).hasStatus(HttpStatus.BAD_GATEWAY)
                .bodyJson().convertTo(ApiError.class).satisfies(error -> {
                    assertThat(error.message())
                            .isEqualTo(String.format("Generator 'generate-chain' failed: %s", StoreAnswers.REJECTED));
                    assertThat(error.submissions()).singleElement().satisfies(submission -> {
                        assertThat(submission.status()).isEqualTo(400);
                        assertThat(submission.responseBody()).isEqualTo(StoreAnswers.REJECTED);
                    });
                });
    }

    @Test
    void bundleLink_sourceFromOtherOrganization_uploadsToReceiverAndVersionsSource() {
        OrganizationData source = testData.registeredOrganization();
        OrganizationData receiver = testData.registeredOrganization();
        GeneratedBundleView sourceBundle = testData.generatedBundleOf(source);
        store.servesTheDocumentsItReceived();

        var linked = orgSim.linkBundle(receiver, linkFrom(source, sourceBundle));

        assertThat(linked).hasStatusOk()
                .bodyJson().convertTo(LinkBundleResponse.class).satisfies(link -> {
                    assertThat(link.sourceVersions()).containsOnlyKeys(sourceBundle.bundleId());
                    assertThat(link.submissions()).extracting(Submission::target)
                            .containsExactly(receiver.documentsUrl(), source.documentsUrl());
                });
    }

    @Test
    void chainGeneration_bundleNameBlank_returnsBadRequestWithoutUploading() {
        OrganizationData organization = testData.registeredOrganization();
        store.acceptsUploads();

        var rejected = orgSim.generateChain(organization, chainNamed(" "));

        assertThat(rejected).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.message").isEqualTo("Field 'bundleName' is required.");
        assertThat(store.uploadsOf(organization)).isEmpty();
    }

    @Test
    void chainGeneration_unreadableRequest_returnsBadRequestWithReason() {
        OrganizationData organization = testData.registeredOrganization();

        var rejected = orgSim.generateChainFromUnreadableRequest(organization);

        assertThat(rejected).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.message").asString().isNotBlank();
    }

    @Test
    void chainGeneration_unregisteredOrganization_returnsNotFound() {
        OrganizationData unregistered = newOrganization();

        var rejected = orgSim.generateChain(unregistered, chainOf(1));

        assertThat(rejected).hasStatus(HttpStatus.NOT_FOUND);
    }

    private static LinkBundleRequest linkFrom(OrganizationData source, GeneratedBundleView bundle) {
        return link().from(new LinkBundleRequest.Source(
                source.id(), bundle.bundleId(), bundle.connectorIds().getFirst(), null)).build();
    }

    private static DocumentForm uploadedDocument(Submission submission) {
        return new DocumentForm(submission.graph(), submission.graphFormat(), submission.signature());
    }
}
