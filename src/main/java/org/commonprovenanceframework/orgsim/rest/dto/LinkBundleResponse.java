package org.commonprovenanceframework.orgsim.rest.dto;

import org.commonprovenanceframework.orgsim.recording.Submission;

import java.util.List;
import java.util.Map;

public record LinkBundleResponse(
        String bundleId,
        List<String> connectorIds,
        Map<String, String> sourceVersions,
        List<Submission> submissions
) {
}
