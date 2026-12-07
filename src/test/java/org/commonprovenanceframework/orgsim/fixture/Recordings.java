package org.commonprovenanceframework.orgsim.fixture;

import org.commonprovenanceframework.orgsim.domain.SimulatedOrganization;
import org.commonprovenanceframework.orgsim.recording.Submission;
import org.commonprovenanceframework.orgsim.recording.SubmissionRecorder;

import java.util.Arrays;
import java.util.stream.Collectors;

public final class Recordings {

    public static final String NEVER_OPENED = "never-opened";

    private Recordings() {
    }

    public static String openFor(SubmissionRecorder recorder, SimulatedOrganization... organizations) {
        return recorder.open(Arrays.stream(organizations).collect(Collectors.toMap(
                SimulatedOrganization::organizationId, organization -> organization.storage().baseUrl())));
    }

    public static Submission begin(SubmissionRecorder recorder, String recordingId, Submission upload) {
        return recorder.begin(recordingId, upload.organizationId(), upload.target(), upload.bundleId(),
                upload.graph(), upload.graphFormat(), upload.signature());
    }
}
