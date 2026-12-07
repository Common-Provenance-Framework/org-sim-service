package org.commonprovenanceframework.orgsim.rest.dto;

import org.commonprovenanceframework.orgsim.recording.Submission;

import java.util.List;

public record PopulateBundleResponse(
        String versionId,
        List<Submission> submissions
) {
}
