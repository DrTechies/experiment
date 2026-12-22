package dev.gptid;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ModrinthManagerTest {
    @Test void restrictsModsToExactGameVersionAndFabric() {
        var good=JsonParser.parseString("{\"game_versions\":[\"26.3\"],\"loaders\":[\"fabric\"]}").getAsJsonObject();
        var badGame=JsonParser.parseString("{\"game_versions\":[\"26.2\"],\"loaders\":[\"fabric\"]}").getAsJsonObject();
        var badLoader=JsonParser.parseString("{\"game_versions\":[\"26.3\"],\"loaders\":[\"neoforge\"]}").getAsJsonObject();
        assertTrue(ModrinthManager.isCompatibleVersion(good,"mod"));
        assertFalse(ModrinthManager.isCompatibleVersion(badGame,"mod"));
        assertFalse(ModrinthManager.isCompatibleVersion(badLoader,"mod"));
        assertTrue(ModrinthManager.isCompatibleVersion(good,"shader"));
    }
    @Test void validatesArchivePathsAndFilenames() {
        assertEquals("nice_mod.jar",ModrinthManager.safeFileName("nice mod.jar"));
        assertFalse(ModrinthManager.safeFileName("../escape.jar").contains("/"));
        assertTrue(ModrinthManager.isSafeArchiveEntry("Map/region/r.0.0.mca"));
        assertFalse(ModrinthManager.isSafeArchiveEntry("../escape.txt"));
        assertFalse(ModrinthManager.isSafeArchiveEntry("Map/../../escape.txt"));
        assertFalse(ModrinthManager.isSafeArchiveEntry("/absolute.txt"));
        assertFalse(ModrinthManager.isSafeArchiveEntry("C:\\escape.txt"));
    }
    @Test void usesVanillaMinimumPortalOpening() {
        assertTrue(GptPortalService.isValidFrameSize(2,3));
        assertFalse(GptPortalService.isValidFrameSize(1,3));
        assertFalse(GptPortalService.isValidFrameSize(2,2));
        assertFalse(GptPortalService.isValidFrameSize(3,3));
    }
}
