package org.commonprovenanceframework.orgsim.recording;

public record Submission(
        int sequence,
        String organizationId,
        String target,
        String bundleId,
        String graph,
        String graphFormat,
        String signature,
        Integer status,
        String responseBody,
        String transportError
) {
}
