package org.commonprovenanceframework.orgsim.generator;

import org.commonprovenanceframework.orgsim.recording.Submission;

import java.util.List;

public class GeneratorExecutionException extends RuntimeException {

    private final String operation;
    private final boolean timedOut;
    private String recordingId;
    private List<Submission> submissions;

    public GeneratorExecutionException(String operation, String message, Throwable cause, boolean timedOut) {
        super(message, cause);
        this.operation = operation;
        this.timedOut = timedOut;
    }

    public String operation() {
        return operation;
    }

    public boolean timedOut() {
        return timedOut;
    }

    public String recordingId() {
        return recordingId;
    }

    public List<Submission> submissions() {
        return submissions;
    }

    public void attachRecording(String recordingId, List<Submission> submissions) {
        this.recordingId = recordingId;
        this.submissions = submissions;
    }
}
