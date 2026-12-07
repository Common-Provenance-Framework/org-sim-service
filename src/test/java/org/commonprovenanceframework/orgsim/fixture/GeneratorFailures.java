package org.commonprovenanceframework.orgsim.fixture;

import org.commonprovenanceframework.orgsim.generator.GeneratorExecutionException;

public final class GeneratorFailures {

    private GeneratorFailures() {
    }

    public static GeneratorExecutionException generatorFailure() {
        return new GeneratorExecutionException("operation", "Generator 'operation' failed", null, false);
    }

    public static GeneratorExecutionException generatorTimeout() {
        return new GeneratorExecutionException("operation", "Generator 'operation' timed out", null, true);
    }
}
