package com.caseintake;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class CaseIntakeApplicationTest {

    @Test
    void firstArgumentPipelineSelectsTheCommandLineMode() {
        assertThat(CaseIntakeApplication.isPipeline(new String[] {"pipeline", "--mode", "replay"})).isTrue();
        assertThat(CaseIntakeApplication.isPipeline(new String[0])).isFalse();
        assertThat(CaseIntakeApplication.isPipeline(new String[] {"--server.port=9000"})).isFalse();
    }
}
