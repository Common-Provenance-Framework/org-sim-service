package org.commonprovenanceframework.orgsim.recording;

import java.util.List;

public record Recorded<T>(T value, List<Submission> submissions) {
}
