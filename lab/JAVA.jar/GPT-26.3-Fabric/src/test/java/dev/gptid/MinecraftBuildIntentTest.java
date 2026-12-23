package dev.gptid;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MinecraftBuildIntentTest {
    @Test
    void recognizesTheExactInGameRequest() {
        MinecraftBuildIntent.Request request =
            MinecraftBuildIntent.parse("You make me a tiny house just 20 blocks away");
        assertNotNull(request);
        assertEquals(MinecraftBuildIntent.Structure.TINY_HOUSE, request.structure());
        assertEquals(20, request.distanceBlocks());
    }

    @Test
    void parsesDistanceAndClampsItToSafeBuildRange() {
        assertEquals(20, MinecraftBuildIntent.parse("please build me a small cabin").distanceBlocks());
        assertEquals(12, MinecraftBuildIntent.parse("create a house 12 blocks ahead").distanceBlocks());
        assertEquals(64, MinecraftBuildIntent.parse("make a hut 90 blocks away").distanceBlocks());
        assertEquals(5, MinecraftBuildIntent.parse("build a shelter 2 blocks away").distanceBlocks());
    }

    @Test
    void ignoresAdviceAndNonHouseStatements() {
        assertNull(MinecraftBuildIntent.parse("How do I build a house?"));
        assertNull(MinecraftBuildIntent.parse("What blocks should I use for a cabin?"));
        assertNull(MinecraftBuildIntent.parse("I like the house you built."));
        assertNull(MinecraftBuildIntent.parse("Make me a garden."));
    }
}
