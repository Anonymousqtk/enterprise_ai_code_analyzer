package com.enterprise.codeintelligence.modules.javaanalysis.infrastructure;

import static org.assertj.core.api.Assertions.*;
import org.junit.jupiter.api.Test;

/** Checkstyle CLI error count is a nonzero successful scan, unlike Semgrep. */
class SourceEngineDockerWorkerTest {
    @Test void acceptsCheckstyleNativeErrorCountAndCapsAt255(){
        assertThat(SourceEngineDockerWorker.checkstyleExitMatches(0,0)).isTrue();
        assertThat(SourceEngineDockerWorker.checkstyleExitMatches(3,3)).isTrue();
        assertThat(SourceEngineDockerWorker.checkstyleExitMatches(255,600)).isTrue();
        assertThat(SourceEngineDockerWorker.checkstyleExitMatches(1,3)).isFalse();
        assertThat(SourceEngineDockerWorker.checkstyleExitMatches(0,3)).isFalse();
    }
}
