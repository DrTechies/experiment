package dev.gptid;

import com.google.gson.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Instant;
import java.util.UUID;

public final class ChatStore {
    private final Path file;
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
    private final JsonArray messages = new JsonArray();

    public ChatStore(Path file) {
        this.file = file;
        try {
            Files.createDirectories(file.getParent());
            if (Files.exists(file)) {
                JsonElement parsed = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
                if (parsed.isJsonArray()) parsed.getAsJsonArray().forEach(messages::add);
                else if (parsed.isJsonObject() && parsed.getAsJsonObject().has("messages")) {
                    parsed.getAsJsonObject().getAsJsonArray("messages").forEach(messages::add);
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException("Unable to load GPT chat history from " + file, e);
        }
    }

    public synchronized void append(String role, String content) {
        JsonObject item = new JsonObject();
        item.addProperty("role", role);
        item.addProperty("content", content);
        item.addProperty("timestamp", Instant.now().toString());
        messages.add(item);
        save();
    }

    public synchronized void compact() throws Exception {
        StringBuilder summary = new StringBuilder();
        int olderCount = Math.max(0, messages.size() - 80);
        for (int i = 0; i < olderCount; i++) {
            JsonObject message = messages.get(i).getAsJsonObject();
            String role = message.has("role") ? message.get("role").getAsString() : "unknown";
            String content = message.has("content") ? message.get("content").getAsString() : "";
            String line = role + ": " + content.replaceAll("\\s+", " ").trim();
            if (summary.length() < 12000) {
                int remaining = 12000 - summary.length();
                summary.append(line, 0, Math.min(Math.min(line.length(), 300), remaining)).append('\n');
            }
        }

        JsonArray compacted = new JsonArray();
        if (olderCount > 0) {
            JsonObject memory = new JsonObject();
            memory.addProperty("role", "system");
            memory.addProperty("content", "Compressed conversation memory. Preserve these important details:\n" + summary);
            memory.addProperty("timestamp", Instant.now().toString());
            compacted.add(memory);
        }
        for (int i = olderCount; i < messages.size(); i++) compacted.add(messages.get(i).deepCopy());

        JsonObject archive = new JsonObject();
        archive.add("messages", compacted.deepCopy());
        archive.addProperty("format", "GPT Dimension compacted conversation JSON");
        archive.addProperty("created", Instant.now().toString());

        Path compactFile = file.resolveSibling("chat.zip.json");
        Path tempCompact = file.resolveSibling("chat.zip.json.tmp");
        Files.writeString(tempCompact, gson.toJson(archive), StandardCharsets.UTF_8);
        moveReplace(tempCompact, compactFile);

        if (Files.exists(file)) {
            String token = UUID.randomUUID().toString().replace("-", "").substring(0, 24);
            Path backup = file.resolveSibling("#" + token + ".json.bak");
            Files.copy(file, backup, StandardCopyOption.REPLACE_EXISTING);
        }

        while (messages.size() > 0) messages.remove(messages.size() - 1);
        compacted.forEach(messages::add);
        save();
    }

    private void save() {
        try {
            Files.createDirectories(file.getParent());
            Path temp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(temp, gson.toJson(messages), StandardCharsets.UTF_8);
            moveReplace(temp, file);
        } catch (Exception e) {
            throw new IllegalStateException("Unable to save GPT chat history to " + file, e);
        }
    }

    private static void moveReplace(Path source, Path target) throws Exception {
        try {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
