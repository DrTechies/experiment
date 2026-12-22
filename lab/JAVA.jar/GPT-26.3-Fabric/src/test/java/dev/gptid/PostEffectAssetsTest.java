package dev.gptid;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class PostEffectAssetsTest {
    @Test
    void outlineEffectHasDepthInputAndTwoPasses() throws Exception {
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(
                "assets/gptid/post_effect/outline.json")) {
            assertNotNull(input);
            JsonObject json = JsonParser.parseString(
                new String(input.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
            assertTrue(json.getAsJsonObject("targets").has("swap"));
            JsonArray passes = json.getAsJsonArray("passes");
            assertEquals(2, passes.size());
            JsonArray inputs = passes.get(0).getAsJsonObject().getAsJsonArray("inputs");
            assertEquals("minecraft:main", inputs.get(0).getAsJsonObject().get("target").getAsString());
            assertTrue(inputs.get(1).getAsJsonObject().get("use_depth_buffer").getAsBoolean());
            assertEquals("swap", passes.get(0).getAsJsonObject().get("output").getAsString());
            assertEquals("minecraft:main", passes.get(1).getAsJsonObject().get("output").getAsString());
        }
    }

    @Test
    void outlineShaderUses26Point3SamplerInfoAndFragmentLocations() throws Exception {
        String fragment;
        String vertex;
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(
                "assets/gptid/shaders/post/depth_outline.fsh")) {
            assertNotNull(input);
            fragment = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(
                "assets/gptid/shaders/post/fullscreen.vsh")) {
            assertNotNull(input);
            vertex = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
        assertTrue(fragment.contains("InDepthSampler"));
        assertTrue(fragment.contains("layout(std140) uniform SamplerInfo"));
        assertTrue(fragment.contains("layout(location = 0) in vec2 texCoord"));
        assertTrue(vertex.contains("gl_VertexIndex"));
        assertTrue(vertex.contains("layout(location = 0) out vec2 texCoord"));
    }
}
