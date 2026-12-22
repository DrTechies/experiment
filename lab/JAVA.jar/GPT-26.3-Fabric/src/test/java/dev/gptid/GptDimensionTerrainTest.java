package dev.gptid;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class GptDimensionTerrainTest {
    @Test
    void dimensionUsesNaturalNoiseTerrainWithTheCustomWhiteBiome() throws Exception {
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(
                "data/gpt/dimension/gpt.json")) {
            assertNotNull(input);
            JsonObject json = JsonParser.parseString(
                new String(input.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
            JsonObject generator = json.getAsJsonObject("generator");
            assertEquals("minecraft:noise", generator.get("type").getAsString());
            assertEquals("minecraft:overworld", generator.get("settings").getAsString());
            JsonObject biomeSource = generator.getAsJsonObject("biome_source");
            assertEquals("minecraft:fixed", biomeSource.get("type").getAsString());
            assertEquals("gptid:gpt", biomeSource.get("biome").getAsString());
        }
    }

    @Test
    void portalStoneHasAClientItemDefinition() throws Exception {
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(
                "assets/gptid/items/stone.json")) {
            assertNotNull(input, "gptid:stone must have a client item definition.");
            JsonObject json = JsonParser.parseString(
                new String(input.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
            assertEquals("minecraft:model", json.getAsJsonObject("model").get("type").getAsString());
            assertEquals("gptid:block/stone", json.getAsJsonObject("model").get("model").getAsString());
        }
    }
}
