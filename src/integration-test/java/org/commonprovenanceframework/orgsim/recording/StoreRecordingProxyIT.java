package org.commonprovenanceframework.orgsim.recording;

import static org.assertj.core.api.Assertions.assertThat;
import static org.commonprovenanceframework.orgsim.fixture.Recordings.NEVER_OPENED;
import static org.commonprovenanceframework.orgsim.support.fixture.DocumentData.documentWithEncodedGraph;
import static org.commonprovenanceframework.orgsim.support.fixture.DocumentData.documentWithGraph;
import static org.commonprovenanceframework.orgsim.support.fixture.DocumentData.newDocument;
import static org.commonprovenanceframework.orgsim.support.fixture.OrganizationData.newOrganization;
import static org.commonprovenanceframework.orgsim.support.proxy.Submissions.accepted;
import static org.commonprovenanceframework.orgsim.support.proxy.Submissions.rejected;

import org.commonprovenanceframework.orgsim.fixture.StoreAnswers;
import org.commonprovenanceframework.orgsim.support.IntegrationTest;
import org.commonprovenanceframework.orgsim.support.IntegrationTestData;
import org.commonprovenanceframework.orgsim.support.fixture.DocumentData;
import org.commonprovenanceframework.orgsim.support.fixture.OrganizationData;
import org.commonprovenanceframework.orgsim.support.proxy.GeneratorTraffic;
import org.commonprovenanceframework.orgsim.support.store.StoreStub;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.assertj.RestTestClientResponse;

import java.nio.charset.StandardCharsets;
import java.util.stream.Stream;

@IntegrationTest
class StoreRecordingProxyIT {

    @Autowired
    private GeneratorTraffic generator;

    @Autowired
    private StoreStub store;

    @Autowired
    private SubmissionRecorder recorder;

    @Autowired
    private IntegrationTestData testData;

    @Test
    void documentUpload_storeAccepts_forwardsUploadAndRecordsAnswer() {
        OrganizationData organization = newOrganization();
        DocumentData document = newDocument();
        String recording = testData.recordingFor(organization);
        store.acceptsUploads();

        var answer = generator.uploadDocument(recording, organization, document);

        assertThat(answer).hasStatus(HttpStatus.CREATED)
                .hasContentType(MediaType.APPLICATION_JSON)
                .hasBodyTextEqualTo(StoreAnswers.ACCEPTED);
        assertThat(store.uploadsOf(organization)).containsExactly(document.form());
        assertThat(recorder.close(recording)).containsExactly(accepted(1, organization, document));
    }

    @Test
    void documentUpload_storeRejects_passesRejectionOnAndRecordsIt() {
        OrganizationData organization = newOrganization();
        DocumentData document = newDocument();
        String recording = testData.recordingFor(organization);
        store.rejectsUploads();

        var answer = generator.uploadDocument(recording, organization, document);

        assertThat(answer).hasStatus(HttpStatus.BAD_REQUEST).hasBodyTextEqualTo(StoreAnswers.REJECTED);
        assertThat(recorder.close(recording)).containsExactly(rejected(1, organization, document));
    }

    @Test
    void documentUpload_severalUploads_recordsThemInArrivalOrder() {
        OrganizationData organization = newOrganization();
        DocumentData first = newDocument();
        DocumentData second = newDocument();
        String recording = testData.recordingFor(organization);
        store.acceptsUploads();

        generator.uploadDocument(recording, organization, first);
        generator.uploadDocument(recording, organization, second);

        assertThat(recorder.close(recording))
                .containsExactly(accepted(1, organization, first), accepted(2, organization, second));
    }

    @Test
    void documentUpload_storeDropsConnection_returnsBadGatewayAndRecordsTransportError() {
        OrganizationData organization = newOrganization();
        String recording = testData.recordingFor(organization);
        store.dropsConnections();

        var answer = generator.uploadDocument(recording, organization, newDocument());

        assertThat(answer).hasStatus(HttpStatus.BAD_GATEWAY);
        assertThat(recorder.close(recording)).singleElement().satisfies(submission -> {
            assertThat(submission.status()).isNull();
            assertThat(submission.transportError()).isNotBlank().isEqualTo(bodyTextOf(answer));
        });
    }

    @Test
    void documentFetch_storeHoldsDocument_returnsItWithoutRecording() {
        OrganizationData organization = newOrganization();
        DocumentData document = newDocument();
        String recording = testData.recordingFor(organization);
        store.holds(organization, document);

        var answer = generator.getDocument(recording, organization, document);

        assertThat(answer).hasStatusOk().bodyJson().extractingPath("$.graph").isEqualTo(document.form().graph());
        assertThat(recorder.close(recording)).isEmpty();
    }

    @Test
    void documentUpload_recordingNeverOpened_returnsNotFoundWithoutReachingStore() {
        OrganizationData organization = newOrganization();
        store.acceptsUploads();

        var answer = generator.uploadDocument(NEVER_OPENED, organization, newDocument());

        assertThat(answer).hasStatus(HttpStatus.NOT_FOUND).hasBodyTextEqualTo(String.format(
                "Recording '%s' has no Store address for organization '%s'.", NEVER_OPENED, organization.id()));
        assertThat(store.uploadsOf(organization)).isEmpty();
    }

    @Test
    void documentUpload_organizationOutsideRecording_returnsNotFoundWithoutReachingStore() {
        OrganizationData recorded = newOrganization();
        OrganizationData outsider = newOrganization();
        String recording = testData.recordingFor(recorded);
        store.acceptsUploads();

        var answer = generator.uploadDocument(recording, outsider, newDocument());

        assertThat(answer).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(store.uploadsOf(outsider)).isEmpty();
        assertThat(recorder.close(recording)).isEmpty();
    }

    @ParameterizedTest(name = "graph that is {0}")
    @MethodSource("documentsWithoutSingleBundle")
    void documentUpload_graphWithoutSingleBundle_recordsUploadWithoutBundleId(DocumentData document) {
        OrganizationData organization = newOrganization();
        String recording = testData.recordingFor(organization);
        store.acceptsUploads();

        generator.uploadDocument(recording, organization, document);

        assertThat(store.uploadsOf(organization)).containsExactly(document.form());
        assertThat(recorder.close(recording)).containsExactly(accepted(1, organization, document));
    }

    static Stream<Named<DocumentData>> documentsWithoutSingleBundle() {
        return Stream.of(
                Named.of("not base64", documentWithEncodedGraph("%%%")),
                Named.of("not JSON", documentWithGraph("not json")),
                Named.of("without bundles", documentWithGraph("{\"prefix\":{}}")),
                Named.of("an empty bundle object", documentWithGraph("{\"bundle\":{}}")),
                Named.of("two bundles", documentWithGraph("{\"bundle\":{\"a\":{},\"b\":{}}}")),
                Named.of("a bundle that is no object", documentWithGraph("{\"bundle\":\"a\"}")));
    }

    private static String bodyTextOf(RestTestClientResponse answer) {
        return new String(answer.getExchangeResult().getResponseBodyContent(), StandardCharsets.UTF_8);
    }
}
