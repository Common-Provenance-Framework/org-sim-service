package org.commonprovenanceframework.orgsim.recording;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.commonprovenanceframework.orgsim.fixture.Organizations.ORG_A;
import static org.commonprovenanceframework.orgsim.fixture.Organizations.ORG_B;
import static org.commonprovenanceframework.orgsim.fixture.Organizations.organization;
import static org.commonprovenanceframework.orgsim.fixture.Recordings.NEVER_OPENED;
import static org.commonprovenanceframework.orgsim.fixture.Recordings.begin;
import static org.commonprovenanceframework.orgsim.fixture.Recordings.openFor;
import static org.commonprovenanceframework.orgsim.fixture.StoreAnswers.ACCEPTED;
import static org.commonprovenanceframework.orgsim.fixture.StoreAnswers.REJECTED;
import static org.commonprovenanceframework.orgsim.fixture.Uploads.TRANSPORT_ERROR;
import static org.commonprovenanceframework.orgsim.fixture.Uploads.pendingUpload;
import static org.commonprovenanceframework.orgsim.fixture.Uploads.pendingUploadWithoutBundle;
import static org.commonprovenanceframework.orgsim.fixture.Uploads.rejectedUpload;
import static org.commonprovenanceframework.orgsim.fixture.Uploads.unansweredUpload;

import org.commonprovenanceframework.orgsim.domain.SimulatedOrganization;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.stream.Stream;

class SubmissionRecorderTest {

    private final SubmissionRecorder recorder = new SubmissionRecorder();
    private final SimulatedOrganization orgA = organization(ORG_A);
    private final SimulatedOrganization orgB = organization(ORG_B);

    @Test
    void storeBaseUrl_organizationInRecording_returnsItsStore() {
        String recording = openFor(recorder, orgA, orgB);

        assertThat(recorder.storeBaseUrl(recording, ORG_A)).contains(orgA.storage().baseUrl());
        assertThat(recorder.storeBaseUrl(recording, ORG_B)).contains(orgB.storage().baseUrl());
    }

    @Test
    void storeBaseUrl_organizationOutsideRecording_returnsEmpty() {
        String recording = openFor(recorder, orgA);

        assertThat(recorder.storeBaseUrl(recording, ORG_B)).isEmpty();
    }

    @Test
    void storeBaseUrl_recordingNeverOpened_returnsEmpty() {
        assertThat(recorder.storeBaseUrl(NEVER_OPENED, ORG_A)).isEmpty();
    }

    @Test
    void storeBaseUrl_recordingClosed_returnsEmpty() {
        String recording = openFor(recorder, orgA);
        recorder.close(recording);

        assertThat(recorder.storeBaseUrl(recording, ORG_A)).isEmpty();
    }

    @Test
    void open_calledTwice_returnsDistinctRecordingIds() {
        assertThat(openFor(recorder, orgA)).isNotEqualTo(openFor(recorder, orgA));
    }

    @Test
    void begin_severalUploads_numbersThemInOrder() {
        String recording = openFor(recorder, orgA);

        Submission first = begin(recorder, recording, pendingUpload(1, orgA));
        begin(recorder, recording, pendingUploadWithoutBundle(2, orgA));
        begin(recorder, recording, pendingUpload(3, orgA));

        assertThat(first).isEqualTo(pendingUpload(1, orgA));
        assertThat(recorder.close(recording)).containsExactly(
                pendingUpload(1, orgA), pendingUploadWithoutBundle(2, orgA), pendingUpload(3, orgA));
    }

    @Test
    void begin_twoOpenRecordings_numbersAndKeepsUploadsPerRecording() {
        String recordingForA = openFor(recorder, orgA);
        String recordingForB = openFor(recorder, orgB);

        begin(recorder, recordingForA, pendingUpload(1, orgA));
        begin(recorder, recordingForB, pendingUpload(1, orgB));

        assertThat(recorder.close(recordingForA)).containsExactly(pendingUpload(1, orgA));
        assertThat(recorder.close(recordingForB)).containsExactly(pendingUpload(1, orgB));
    }

    @Test
    void answered_uploadPending_completesUploadWithAnswer() {
        String recording = openFor(recorder, orgA);
        begin(recorder, recording, pendingUpload(1, orgA));

        recorder.answered(recording, 1, 400, REJECTED);

        assertThat(recorder.close(recording)).containsExactly(rejectedUpload(1, orgA));
    }

    @Test
    void failed_uploadPending_completesUploadWithTransportError() {
        String recording = openFor(recorder, orgA);
        begin(recorder, recording, pendingUpload(1, orgA));

        recorder.failed(recording, 1, TRANSPORT_ERROR);

        assertThat(recorder.close(recording)).containsExactly(unansweredUpload(1, orgA));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("completions")
    void completion_recordingAlreadyClosed_isDropped(Completion lateCompletion) {
        String recording = openFor(recorder, orgA);
        begin(recorder, recording, pendingUpload(1, orgA));
        List<Submission> closedBeforeTheCompletion = recorder.close(recording);

        lateCompletion.complete(recorder, recording);

        assertThat(closedBeforeTheCompletion).containsExactly(pendingUpload(1, orgA));
        assertThat(recorder.close(recording)).isEmpty();
    }

    @Test
    void begin_recordingNeverOpened_throwsIllegalStateException() {
        assertThatThrownBy(() -> begin(recorder, NEVER_OPENED, pendingUpload(1, orgA)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(String.format("Recording '%s' is not open.", NEVER_OPENED));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 2})
    void answered_uploadNeverBegun_throwsIllegalArgumentException(int sequence) {
        String recording = openFor(recorder, orgA);
        begin(recorder, recording, pendingUpload(1, orgA));

        assertThatThrownBy(() -> recorder.answered(recording, sequence, 201, ACCEPTED))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(String.format("Recording '%s' has no submission %d.", recording, sequence));
    }

    static Stream<Named<Completion>> completions() {
        return Stream.of(
                Named.of("answered", (recorder, recording) -> recorder.answered(recording, 1, 201, ACCEPTED)),
                Named.of("failed", (recorder, recording) -> recorder.failed(recording, 1, TRANSPORT_ERROR)));
    }

    @FunctionalInterface
    interface Completion {

        void complete(SubmissionRecorder recorder, String recordingId);
    }
}
