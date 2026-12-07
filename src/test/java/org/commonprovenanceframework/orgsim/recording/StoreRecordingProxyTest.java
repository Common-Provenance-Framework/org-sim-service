package org.commonprovenanceframework.orgsim.recording;

import static org.assertj.core.api.Assertions.assertThat;
import static org.commonprovenanceframework.orgsim.fixture.Organizations.ORG_A;
import static org.commonprovenanceframework.orgsim.fixture.Organizations.organization;
import static org.commonprovenanceframework.orgsim.fixture.Recordings.openFor;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import org.commonprovenanceframework.orgsim.store.DocumentForm;
import org.commonprovenanceframework.orgsim.store.StoreClient;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class StoreRecordingProxyTest {

    private final StoreClient store = mock(StoreClient.class);

    @Test
    void uploadDocument_recordingClosedDuringUpload_returnsNotFoundWithoutReachingStore() {
        SubmissionRecorder closedOnFirstUpload = new SubmissionRecorder() {
            @Override
            public Submission begin(String recordingId, String organizationId, String target, String bundleId,
                    String graph, String graphFormat, String signature) {
                close(recordingId);
                return super.begin(recordingId, organizationId, target, bundleId, graph, graphFormat, signature);
            }
        };
        String recording = openFor(closedOnFirstUpload, organization(ORG_A));
        StoreRecordingProxy proxy = new StoreRecordingProxy(closedOnFirstUpload, store);

        ResponseEntity<byte[]> answer = proxy.uploadDocument(recording, ORG_A, ORG_A,
                new DocumentForm(null, null, null));

        assertThat(answer.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(closedOnFirstUpload.close(recording)).isEmpty();
        verifyNoInteractions(store);
    }
}
