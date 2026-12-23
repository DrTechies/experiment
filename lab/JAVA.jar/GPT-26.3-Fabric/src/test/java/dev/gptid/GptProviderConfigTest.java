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
    }

    @Test
    void plannerAndExecutionUseDistinctTranscriptFiles() {
        assertNotEquals(
            GptConfig.configPath().getParent().resolve("gptid/chats/chat.json"),
            GptConfig.configPath().getParent().resolve("gptid/chats/planning.json"));
    }
}
