package dev.gptid;

import com.google.gson.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;

public final class ChatStore {
    private final Path file;
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
    private final JsonArray messages = new JsonArray();
    public ChatStore(Path file) {
        this.file = file;
        try {
            Files.createDirectories(file.getParent());
            if (Files.exists(file)) {
                JsonElement parsed = JsonParser.parseString(Files.readString(file));
                if (parsed.isJsonArray()) parsed.getAsJsonArray().forEach(messages::add);
            }
        } catch (Exception ignored) { }
    }
    public synchronized void append(String role, String content) {
        JsonObject item = new JsonObject();
        item.addProperty("role", role); item.addProperty("content", content);
        item.addProperty("timestamp", Instant.now().toString());
        messages.add(item); save();
    }
    public synchronized void compact() throws Exception {
        // Deterministic local compaction: retain the newest 80 entries and summarize older entries.
        if (messages.size() <= 80) { save(); return; }
        StringBuilder summary = new StringBuilder();
        for (int i=0; i<messages.size()-80; i++) {
            JsonObject m = messages.get(i).getAsJsonObject();
            String line = m.get("role").getAsString()+": "+m.get("content").getAsString();
            if (summary.length() < 12000) summary.append(line, 0, Math.min(line.length(), 300)).append("\n");
        }
        JsonArray compacted = new JsonArray();
        JsonObject memory = new JsonObject();
        memory.addProperty("role", "system");
        memory.addProperty("content", "Compressed conversation memory (preserve as context):\n"+summary);
        memory.addProperty("timestamp", Instant.now().toString());
        compacted.add(memory);
        for (int i=messages.size()-80; i<messages.size(); i++) compacted.add(messages.get(i));
        JsonObject wrapper = new JsonObject(); wrapper.add("messages", compacted);
        Path tmp = file.resolveSibling("chat.zip.json.tmp");
        Files.writeString(tmp, gson.toJson(wrapper), StandardCharsets.UTF_8);
        Files.move(tmp, file.resolveSibling("chat.zip.json"), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        Files.move(file, file.resolveSibling("#"+UUID.randomUUID().toString().replace("-","").substring(0,24)+".json.bak"), StandardCopyOption.REPLACE_EXISTING);
    }
    private void save() {
        try { Files.writeString(file, gson.toJson(messages), StandardCharsets.UTF_8); }
        catch (Exception e) { throw new IllegalStateException(e); }
    }
}
