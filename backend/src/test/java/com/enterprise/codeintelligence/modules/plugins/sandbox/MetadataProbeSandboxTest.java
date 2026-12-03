package com.enterprise.codeintelligence.modules.plugins.sandbox;

import static org.assertj.core.api.Assertions.assertThat;
import com.enterprise.codeintelligence.modules.plugins.infrastructure.PluginRepository.IndexRef;
import org.junit.jupiter.api.Test;

class MetadataProbeSandboxTest {
    private final IndexRef input=new IndexRef("a".repeat(64),1,10);
    @Test void disabledSandboxDoesNotLaunchAnyProcess(){
        var sandbox=new MetadataProbeSandbox(false,"");
        assertThat(sandbox.status().enabled()).isFalse();
        assertThat(sandbox.probe(input).reason()).isEqualTo("SANDBOX_DISABLED");
    }
    @Test void rejectsUnpinnedOrAttackerControlledImageBeforeAnyExecution(){
        for(String value:new String[]{"python:3.12-alpine","evil;rm -rf /",
                "example@sha256:123","https://attacker/repo@sha256:"+"a".repeat(64)}){
            var sandbox=new MetadataProbeSandbox(true,value);
            assertThat(sandbox.status().imagePinned()).isFalse();
            assertThat(sandbox.probe(input).reason()).isEqualTo("IMAGE_NOT_PINNED");
        }
    }
}
