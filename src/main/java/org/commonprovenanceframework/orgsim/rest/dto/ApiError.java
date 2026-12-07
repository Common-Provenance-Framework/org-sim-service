package org.commonprovenanceframework.orgsim.rest.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.commonprovenanceframework.orgsim.recording.Submission;

import java.time.Instant;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiError(
        Instant timestamp,
        int status,
        String error,
        String message,
        List<Submission> submissions
) {
    public static ApiError of(int status, String error, String message) {
        return new ApiError(Instant.now(), status, error, message, null);
    }

    public static ApiError of(int status, String error, String message, List<Submission> submissions) {
        return new ApiError(Instant.now(), status, error, message, submissions);
    }
}
