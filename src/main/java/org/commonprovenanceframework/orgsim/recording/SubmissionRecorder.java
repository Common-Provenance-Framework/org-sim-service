package org.commonprovenanceframework.orgsim.recording;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Component
public class SubmissionRecorder {

    private final ConcurrentMap<String, Recording> recordings = new ConcurrentHashMap<>();

    public SubmissionRecorder() {
    }

    public String open(Map<String, String> storeBaseUrls) {
        String recordingId = UUID.randomUUID().toString();
        recordings.put(recordingId, new Recording(Map.copyOf(storeBaseUrls)));
        return recordingId;
    }

    public Optional<String> storeBaseUrl(String recordingId, String organizationId) {
        Recording recording = recordings.get(recordingId);
        if (recording == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(recording.storeBaseUrls.get(organizationId));
    }

    public Submission begin(String recordingId, String organizationId, String target,
            String bundleId, String graph, String graphFormat, String signature) {
        Recording recording = recordings.get(recordingId);
        if (recording != null) {
            synchronized (recording) {
                if (!recording.closed) {
                    Submission submission = new Submission(recording.submissions.size() + 1, organizationId,
                            target, bundleId, graph, graphFormat, signature, null, null, null);
                    recording.submissions.add(submission);
                    return submission;
                }
            }
        }
        throw new IllegalStateException(String.format("Recording '%s' is not open.", recordingId));
    }

    public void answered(String recordingId, int sequence, int status, String responseBody) {
        complete(recordingId, sequence, status, responseBody, null);
    }

    public void failed(String recordingId, int sequence, String transportError) {
        complete(recordingId, sequence, null, null, transportError);
    }

    public List<Submission> close(String recordingId) {
        Recording recording = recordings.remove(recordingId);
        if (recording == null) {
            return List.of();
        }
        synchronized (recording) {
            recording.closed = true;
            return List.copyOf(recording.submissions);
        }
    }

    private void complete(String recordingId, int sequence, Integer status, String responseBody,
            String transportError) {
        Recording recording = recordings.get(recordingId);
        if (recording == null) {
            return;
        }
        synchronized (recording) {
            if (recording.closed) {
                return;
            }
            if (sequence < 1 || sequence > recording.submissions.size()) {
                throw new IllegalArgumentException(
                        String.format("Recording '%s' has no submission %d.", recordingId, sequence));
            }
            Submission pending = recording.submissions.get(sequence - 1);
            recording.submissions.set(sequence - 1, new Submission(pending.sequence(), pending.organizationId(),
                    pending.target(), pending.bundleId(), pending.graph(), pending.graphFormat(),
                    pending.signature(), status, responseBody, transportError));
        }
    }

    private static final class Recording {

        private final Map<String, String> storeBaseUrls;
        private final List<Submission> submissions = new ArrayList<>();
        private boolean closed;

        private Recording(Map<String, String> storeBaseUrls) {
            this.storeBaseUrls = storeBaseUrls;
        }
    }
}
