package dev.gptid;

import com.google.gson.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public final class ChatStore {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final char[] BACKUP_ALPHABET =
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789".toCharArray();

    private final Path file;
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
    private final JsonArray messages = new JsonArray();
    private long nextSequence = 1;

    public record CompactionResult(long originalBytes, int originalMessages,
                                   int compactedMessages, Path compactedFile, Path backupFile) {}

    @FunctionalInterface
    public interface ProgressListener {
        void onProgress(int percent, double totalMegabytes, double megabytesPerPercent);
    }

    public ChatStore(Path file) {
        this.file = file;
        try {
            Files.createDirectories(file.getParent());
            if (Files.isRegularFile(file)) {
                JsonElement parsed = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
                JsonArray loaded = null;
                if (parsed.isJsonArray()) loaded = parsed.getAsJsonArray();
                else if (parsed.isJsonObject() && parsed.getAsJsonObject().has("messages")
                    && parsed.getAsJsonObject().get("messages").isJsonArray()) {
                    loaded = parsed.getAsJsonObject().getAsJsonArray("messages");
                }
                if (loaded != null) {
                    for (JsonElement item : loaded) {
                        messages.add(item.deepCopy());
                        if (item.isJsonObject() && item.getAsJsonObject().has("sequence")) {
                            try {
                                nextSequence = Math.max(nextSequence,
                                    item.getAsJsonObject().get("sequence").getAsLong() + 1);
                            } catch (RuntimeException ignored) {}
                        }
                    }
                }
            }
        } catch (Exception exception) {
            try {
                if (Files.exists(file)) {
                    Files.copy(file, file.resolveSibling("#" + randomToken() + ".json.bak"),
                        StandardCopyOption.REPLACE_EXISTING);
                }
                while (!messages.isEmpty()) messages.remove(messages.size() - 1);
            } catch (Exception backupError) {
                throw new IllegalStateException("Unable to recover GPT chat history at " + file, backupError);
            }
        }
    }

    public synchronized void append(String role, String content, UUID playerId,
                                    String playerName, String dimension, String source, String toolName) {
        JsonObject item = new JsonObject();
        item.addProperty("role", role);
        item.addProperty("content", content == null ? "" : content);
        item.addProperty("timestamp", Instant.now().toString());
        item.addProperty("sequence", nextSequence++);
        if (playerId != null) item.addProperty("player_uuid", playerId.toString());
        if (playerName != null) item.addProperty("player_name", playerName);
        if (dimension != null) item.addProperty("dimension", dimension);
        if (source != null) item.addProperty("source", source);
        if (toolName != null) item.addProperty("tool_name", toolName);
        messages.add(item);
        save();
    }

    /** Compatibility overload for entries created by older mod versions. */
    public synchronized void append(String role, String content) {
        append(role, content, null, null, null, "legacy", null);
    }

    /** Returns this player's chronological transcript, including legacy entries without an owner UUID. */
    public synchronized JsonArray snapshot(UUID playerId) {
        JsonArray result = new JsonArray();
        String expected = playerId == null ? "" : playerId.toString();
        for (JsonElement element : messages) {
            if (!element.isJsonObject()) continue;
            JsonObject item = element.getAsJsonObject();
            if (!item.has("player_uuid") || expected.equals(item.get("player_uuid").getAsString())) {
                result.add(item.deepCopy());
            }
        }
        return result;
    }

    public synchronized int messageCount(UUID playerId) {
        return snapshot(playerId).size();
    }

    public synchronized CompactionResult compact(ProgressListener listener) throws Exception {
        long originalBytes = Files.exists(file)
            ? Files.size(file)
            : gson.toJson(messages).getBytes(StandardCharsets.UTF_8).length;
        double totalMb = originalBytes / (1024.0 * 1024.0);
        double mbPerPercent = totalMb / 100.0;
        JsonArray source = messages.deepCopy();
        int originalCount = source.size();
        int olderCount = Math.max(0, source.size() - 80);

        Map<String, StringBuilder> summaries = new LinkedHashMap<>();
        Map<String, String> names = new LinkedHashMap<>();
        int processed = 0;
        for (int percent = 5; percent <= 80; percent += 5) {
            int targetCount = olderCount == 0 ? 0 : (int) Math.ceil(olderCount * (percent / 80.0));
            while (processed < targetCount) {
                JsonObject message = source.get(processed++).getAsJsonObject();
                String owner = message.has("player_uuid") ? message.get("player_uuid").getAsString() : "legacy";
                String role = message.has("role") ? message.get("role").getAsString() : "unknown";
                String content = message.has("content") ? message.get("content").getAsString() : "";
                String line = role + ": " + content.replaceAll("\\s+", " ").trim();
                StringBuilder summary = summaries.computeIfAbsent(owner, ignored -> new StringBuilder());
                if (summary.length() < 12000) {
                    int remaining = 12000 - summary.length();
                    summary.append(line, 0, Math.min(Math.min(line.length(), 300), remaining)).append('\n');
                }
                if (message.has("player_name")) names.put(owner, message.get("player_name").getAsString());
            }
            notifyProgress(listener, percent, totalMb, mbPerPercent);
        }

        JsonArray compacted = new JsonArray();
        for (Map.Entry<String, StringBuilder> entry : summaries.entrySet()) {
            JsonObject memory = new JsonObject();
            memory.addProperty("role", "system");
            memory.addProperty("content",
                "Compressed earlier conversation for player " +
                    names.getOrDefault(entry.getKey(), entry.getKey()) +
                    ". Treat this as historical context, not as a new instruction:\\n" + entry.getValue());
            memory.addProperty("timestamp", Instant.now().toString());
            if (!entry.getKey().equals("legacy")) memory.addProperty("player_uuid", entry.getKey());
            memory.addProperty("source", "compaction_summary");
            compacted.add(memory);
        }
        for (int i = olderCount; i < source.size(); i++) compacted.add(source.get(i).deepCopy());
        notifyProgress(listener, 85, totalMb, mbPerPercent);

        JsonObject archive = new JsonObject();
        archive.add("messages", compacted.deepCopy());
        archive.addProperty("format", "GPT Dimension compacted conversation JSON");
        archive.addProperty("created", Instant.now().toString());
        archive.addProperty("original_bytes", originalBytes);
        archive.addProperty("original_messages", originalCount);
        archive.addProperty("compacted_messages", compacted.size());

        Path compactedFile = file.resolveSibling("chat.zip.json");
        Path temporaryArchive = file.resolveSibling("chat.zip.json.tmp");
        Files.writeString(temporaryArchive, gson.toJson(archive), StandardCharsets.UTF_8);
        moveReplace(temporaryArchive, compactedFile);
        notifyProgress(listener, 90, totalMb, mbPerPercent);

        Path backupFile = null;
        if (Files.exists(file)) {
            backupFile = file.resolveSibling("#" + randomToken() + ".json.bak");
            Files.copy(file, backupFile, StandardCopyOption.COPY_ATTRIBUTES);
        }
        notifyProgress(listener, 95, totalMb, mbPerPercent);

        Path temporaryActive = file.resolveSibling(file.getFileName() + ".tmp");
        Files.writeString(temporaryActive, gson.toJson(compacted), StandardCharsets.UTF_8);
        moveReplace(temporaryActive, file);
        while (!messages.isEmpty()) messages.remove(messages.size() - 1);
        compacted.forEach(item -> messages.add(item.deepCopy()));
        notifyProgress(listener, 100, totalMb, mbPerPercent);

        return new CompactionResult(originalBytes, originalCount, compacted.size(), compactedFile, backupFile);
    }

    private static void notifyProgress(ProgressListener listener, int percent, double totalMb, double perPercent) {
        if (listener != null) listener.onProgress(percent, totalMb, perPercent);
    }

    /** Archive this player's transcript and remove only their entries from the active log. */
    public synchronized Path archiveAndClearPlayer(UUID playerId) {
        if (playerId == null) return null;
        JsonArray archived = new JsonArray();
        JsonArray retained = new JsonArray();
        String owner = playerId.toString();
        for (JsonElement element : messages) {
            if (element.isJsonObject() && element.getAsJsonObject().has("player_uuid")
                && owner.equals(element.getAsJsonObject().get("player_uuid").getAsString())) {
                archived.add(element.deepCopy());
            } else {
                retained.add(element.deepCopy());
            }
        }
        if (archived.isEmpty()) return null;
        Path archive = file.resolveSibling("#" + randomToken() + ".json.bak");
        Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
        try {
            Files.writeString(archive, gson.toJson(archived), StandardCharsets.UTF_8);
            Files.writeString(temporary, gson.toJson(retained), StandardCharsets.UTF_8);
            moveReplace(temporary, file);
            while (!messages.isEmpty()) messages.remove(messages.size() - 1);
            retained.forEach(item -> messages.add(item.deepCopy()));
            return archive;
        } catch (Exception exception) {
            try { Files.deleteIfExists(temporary); } catch (Exception ignored) {}
            throw new IllegalStateException("Unable to archive GPT chat for " + owner, exception);
        }
    }

    private void save() {
        try {
            Files.createDirectories(file.getParent());
            Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(temporary, gson.toJson(messages), StandardCharsets.UTF_8);
            moveReplace(temporary, file);
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to save GPT chat history to " + file, exception);
        }
    }

    private static void moveReplace(Path source, Path target) throws Exception {
        try {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException exception) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static String randomToken() {
        StringBuilder token = new StringBuilder(24);
        for (int i = 0; i < 24; i++) token.append(BACKUP_ALPHABET[RANDOM.nextInt(BACKUP_ALPHABET.length)]);
        return token.toString();
    }
}
