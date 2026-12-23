package dev.gptid;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class RequiredModsTest {
    @Test
    void mainModDeclaresAllRequiredCompanionLibraries() throws Exception {
        try (InputStream input = getClass().getClassLoader().getResourceAsStream("fabric.mod.json")) {
            assertNotNull(input);
            JsonObject metadata = JsonParser.parseString(
                new String(input.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
            JsonObject depends = metadata.getAsJsonObject("depends");
            assertEquals(">=1.0.0", depends.get("ollama_api").getAsString());
            assertEquals(">=1.0.0", depends.get("remote_map_build_api").getAsString());
            assertEquals(">=3.9.7", depends.get("yet_another_config_lib_v3").getAsString());
            assertEquals(">=5.5.7", depends.get("geckolib").getAsString());
        }
    }
}
