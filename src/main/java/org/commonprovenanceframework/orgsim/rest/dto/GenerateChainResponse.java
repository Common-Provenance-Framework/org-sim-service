package org.commonprovenanceframework.orgsim.rest.dto;

import org.commonprovenanceframework.orgsim.recording.Submission;

import java.util.List;

public record GenerateChainResponse(
        List<GeneratedBundleView> bundles,
        List<Submission> submissions
) {
}
