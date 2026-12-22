package dev.gptid;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ChatPersistenceTest {
    @TempDir Path temporaryDirectory;

    @Test
    void archiveRemovesOnlyTheSelectedPlayersChatAndUsesRequiredBackupName() throws Exception {
        Path log = temporaryDirectory.resolve("chat.json");
        ChatStore store = new ChatStore(log);
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        store.append("user", "first user", first, "First", "minecraft:overworld", "plain_chat", null);
        store.append("assistant", "first answer", first, "First", "minecraft:overworld", "assistant_reply", null);
        store.append("user", "second user", second, "Second", "minecraft:overworld", "plain_chat", null);

        Path archive = store.archiveAndClearPlayer(first);
        assertNotNull(archive);
        String name = archive.getFileName().toString();
        assertTrue(name.startsWith("#"));
        assertTrue(name.endsWith(".json.bak"));
        assertEquals(24, name.length() - "#".length() - ".json.bak".length());
        assertTrue(name.substring(1, 25).matches("[A-Za-z0-9]{24}"));

        JsonArray archived = JsonParser.parseString(
            Files.readString(archive, StandardCharsets.UTF_8)).getAsJsonArray();
        assertEquals(2, archived.size());
        assertEquals(0, store.messageCount(first));
        assertEquals(1, store.messageCount(second));

        ChatStore reloaded = new ChatStore(log);
        assertEquals(0, reloaded.messageCount(first));
        assertEquals(1, reloaded.messageCount(second));
    }

    @Test
    void compactionEmitsTwentyFivePercentStagesAndKeepsRecentHistory() throws Exception {
        Path log = temporaryDirectory.resolve("compact.json");
        ChatStore store = new ChatStore(log);
        UUID player = UUID.randomUUID();
        for (int i = 0; i < 100; i++) {
            store.append(i % 2 == 0 ? "user" : "assistant", "message-" + i,
                player, "Player", "minecraft:overworld", "test", null);
        }

        List<Integer> progress = new ArrayList<>();
        ChatStore.CompactionResult result = store.compact(
            (percent, total, perPercent) -> progress.add(percent));
        assertEquals(20, progress.size());
        for (int i = 0; i < 20; i++) assertEquals((i + 1) * 5, progress.get(i));
        assertTrue(Files.isRegularFile(result.compactedFile()));
        assertTrue(Files.isRegularFile(result.backupFile()));
        assertEquals(81, result.compactedMessages());
        assertEquals(81, store.messageCount(player));
    }

    @Test
    void longTermMemoryRefusesCredentialsInsteadOfPersistingThem() {
        Path memoryFile = temporaryDirectory.resolve("secure-memory.json");
        UUID player = UUID.randomUUID();
        MemoryStore memory = new MemoryStore(memoryFile);

        assertTrue(memory.remember(player, "Player", "API key", "sk-example-private-key")
            .startsWith("Memory error:"));
        assertTrue(memory.remember(player, "Player", "Recovery info", "my one-time code is 123456")
            .startsWith("Memory error:"));
        assertEquals("No saved memories yet.", memory.recall(player, null));

        MemoryStore reopened = new MemoryStore(memoryFile);
        assertEquals("No saved memories yet.", reopened.recall(player, null));
    }

    @Test
    void longTermMemorySurvivesStoreRecreation() {
        Path memoryFile = temporaryDirectory.resolve("memory.json");
        UUID player = UUID.randomUUID();
        MemoryStore first = new MemoryStore(memoryFile);
        assertTrue(first.remember(player, "Player", "Preferred name", "ChatGPT").startsWith("Saved"));
        MemoryStore reopened = new MemoryStore(memoryFile);
        assertTrue(reopened.recall(player, "Preferred name").contains("ChatGPT"));
        assertTrue(reopened.promptContext(player).contains("Preferred name"));
    }
}
