package org.commonprovenanceframework.orgsim.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.commonprovenanceframework.orgsim.recording.Submission;
import org.commonprovenanceframework.orgsim.recording.SubmissionRecorder;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

class ObservedRecorder extends SubmissionRecorder {

    private final Map<String, Map<String, String>> opened = new LinkedHashMap<>();
    private final List<String> closed = new ArrayList<>();

    @Override
    public String open(Map<String, String> storeBaseUrls) {
        String recordingId = super.open(storeBaseUrls);
        opened.put(recordingId, storeBaseUrls);
        return recordingId;
    }

    @Override
    public List<Submission> close(String recordingId) {
        closed.add(recordingId);
        return super.close(recordingId);
    }

    Set<String> opened() {
        return opened.keySet();
    }

    List<String> closed() {
        return closed;
    }

    String onlyRecording() {
        assertThat(opened).hasSize(1);
        return opened.keySet().iterator().next();
    }

    String lastRecording() {
        return opened.keySet().stream().reduce((first, second) -> second).orElseThrow();
    }

    Map<String, String> storesHeldBy(String recordingId) {
        Map<String, String> held = new LinkedHashMap<>();
        opened.get(recordingId).keySet().forEach(organizationId ->
                storeBaseUrl(recordingId, organizationId).ifPresent(url -> held.put(organizationId, url)));
        return held;
    }
}
