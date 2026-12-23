package dev.gptid;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OllamaManagerTest {
    @Test
    void detectsConfiguredModelByItsExactTag() {
        String tags = """
            {"models":[{"name":"llama3.2:latest"},{"name":"qwen2.5:0.5b","model":"qwen2.5:0.5b"}]}
            """;
        assertTrue(OllamaManager.containsModel(tags, "qwen2.5:0.5b"));
        assertFalse(OllamaManager.containsModel(tags, "qwen2.5:1.5b"));
    }

    @Test
    void malformedOrEmptyResponsesNeverClaimTheModelExists() {
        assertFalse(OllamaManager.containsModel("{}", "qwen2.5:0.5b"));
        assertFalse(OllamaManager.containsModel("not json", "qwen2.5:0.5b"));
        assertFalse(OllamaManager.containsModel("{\"models\":[]}", "qwen2.5:0.5b"));
    }
}
