package dev.gptid;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GptSpawnTargetTest {
    @Test
    void acceptsPortalTarget() {
        assertEquals(GptSpawnTarget.Kind.PORTAL, GptSpawnTarget.parse("portal"));
    }

    @Test
    void acceptsChatGptFriendlyAliasesCaseInsensitively() {
        for (String alias : new String[]{"chatgpt", "GPT", "ai", "me", "steve", "agent",
            "artificial", "intelligence", "artificial intelligence", "artificial intellgince",
            "gptid:chatgpt"}) {
            assertEquals(GptSpawnTarget.Kind.CHATGPT, GptSpawnTarget.parse(alias), alias);
        }
    }

    @Test
    void acceptsNothingnessTarget() {
        for (String alias : new String[]{"none", "nothingness", "gptid:none"}) {
            assertEquals(GptSpawnTarget.Kind.NONE, GptSpawnTarget.parse(alias), alias);
        }
    }

    @Test
    void rejectsUnknownTarget() {
        assertEquals(GptSpawnTarget.Kind.UNKNOWN, GptSpawnTarget.parse("not-an-entity"));
    }
}
