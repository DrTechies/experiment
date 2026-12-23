package dev.gptid;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GptProviderConfigTest {
    @Test
    void providerDefaultsToNoneAndRemoteCallsAreOptIn() {
        GptConfig config = GptConfig.current();
        assertEquals(GptConfig.Provider.NONE, config.provider);
        assertFalse(config.allowRemoteProvider);
        assertTrue(config.planningEnabled);
        assertTrue(config.autoSetupOllama);
    }
}
