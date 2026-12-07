package org.commonprovenanceframework.orgsim.fixture;

import static org.junit.jupiter.params.provider.Arguments.arguments;

import org.junit.jupiter.api.Named;
import org.junit.jupiter.params.provider.Arguments;

public final class Cases {

    private Cases() {
    }

    public static Arguments invalid(String description, Object input, String message) {
        return arguments(Named.of(description, input), message);
    }
}
