package org.commonprovenanceframework.orgsim.rest.dto;

public record GenerateChainRequest(
        String bundleName,
        Integer length,
        Integer branching
) {
    public int lengthOrDefault() {
        return length == null ? 1 : length;
    }

    public int branchingOrDefault() {
        return branching == null ? 1 : branching;
    }
}
