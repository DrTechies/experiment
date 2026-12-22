package dev.gptid;

import com.google.gson.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.function.IntConsumer;

public final class ChatStore {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final char[] BACKUP_ALPHABET =
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789".toCharArray();

    private final Path file;
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
    private final JsonArray messages = new JsonArray();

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
            if (Files.exists(file)) {
                JsonElement parsed = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
                if (parsed.isJsonArray()) {
                    parsed.getAsJsonArray().forEach(item -> messages.add(item.deepCopy()));
                } else if (parsed.isJsonObject() && parsed.getAsJsonObject().has("messages")
                    && parsed.getAsJsonObject().get("messages").isJsonArray()) {
                    parsed.getAsJsonObject().getAsJsonArray("messages").forEach(item -> messages.add(item.deepCopy()));
                }
            }
        } catch (Exception exception) {
            try {
                if (Files.exists(file)) {
                    Files.copy(file, file.resolveSibling("#" + randomToken() + ".corrupt.json.bak"),
                        StandardCopyOption.REPLACE_EXISTING);
                }
                while (messages.size() > 0) messages.remove(messages.size() - 1);
            } catch (Exception backupError) {
                throw new IllegalStateException("Unable to recover GPT chat history at " + file, backupError);
            }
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

    public synchronized JsonArray snapshot() {
        return messages.deepCopy();
    }

    public synchronized CompactionResult compact(ProgressListener listener) throws Exception {
        long originalBytes = Files.exists(file) ? Files.size(file) : gson.toJson(messages).getBytes(StandardCharsets.UTF_8).length;
        double totalMb = originalBytes / (1024.0 * 1024.0);
        double mbPerPercent = totalMb / 100.0;
        JsonArray source = messages.deepCopy();
        int originalCount = source.size();
        int olderCount = Math.max(0, source.size() - 80);
        JsonArray compacted = new JsonArray();
        StringBuilder summary = new StringBuilder();

        int emittedPercent = 0;
        for (int i = 0; i < olderCount; i++) {
            JsonObject message = source.get(i).getAsJsonObject();
            String role = message.has("role") ? message.get("role").getAsString() : "unknown";
            String content = message.has("content") ? message.get("content").getAsString() : "";
            String line = role + ": " + content.replaceAll("\\s+", " ").trim();

            if (summary.length() < 12000) {
                int remaining = 12000 - summary.length();
                summary.append(line, 0, Math.min(Math.min(line.length(), 300), remaining)).append('\n');
            }

            int targetPercent = olderCount == 0 ? 80
                : (int) ((i + 1) * 80.0 / olderCount / 5.0) * 5;
            targetPercent = Math.min(80, targetPercent);
            while (emittedPercent < targetPercent) {
                emittedPercent += 5;
                notifyProgress(listener, emittedPercent, totalMb, mbPerPercent);
            }
        }

        while (emittedPercent < 80) {
            emittedPercent += 5;
            notifyProgress(listener, emittedPercent, totalMb, mbPerPercent);
        }

        if (olderCount > 0) {
            JsonObject memory = new JsonObject();
            memory.addProperty("role", "system");
            memory.addProperty("content",
                "Compressed conversation memory. Preserve these details as context:\n" + summary);
            memory.addProperty("timestamp", Instant.now().toString());
            compacted.add(memory);
        }
        for (int i = olderCount; i < source.size(); i++) {
            compacted.add(source.get(i).deepCopy());
        }
        notifyProgress(listener, 85, totalMb, mbPerPercent);

        JsonObject archive = new JsonObject();
        archive.add("messages", compacted.deepCopy());
        archive.addProperty("format", "GPT Dimension compacted conversation JSON");
        archive.addProperty("created", Instant.now().toString());
        archive.addProperty("original_bytes", originalBytes);
        archive.addProperty("original_messages", originalCount);
        archive.addProperty("compacted_messages", compacted.size());

        Path compactedFile = file.resolveSibling("chat.zip.json");
        Path tempCompacted = file.resolveSibling("chat.zip.json.tmp");
        Files.writeString(tempCompacted, gson.toJson(archive), StandardCharsets.UTF_8);
        moveReplace(tempCompacted, compactedFile);
        notifyProgress(listener, 90, totalMb, mbPerPercent);

        Path backupFile = null;
        if (Files.exists(file)) {
            backupFile = file.resolveSibling("#" + randomToken() + ".json.bak");
            Files.copy(file, backupFile, StandardCopyOption.COPY_ATTRIBUTES);
        }
        notifyProgress(listener, 95, totalMb, mbPerPercent);

        Path tempActive = file.resolveSibling(file.getFileName() + ".tmp");
        Files.writeString(tempActive, gson.toJson(compacted), StandardCharsets.UTF_8);
        moveReplace(tempActive, file);

        while (messages.size() > 0) messages.remove(messages.size() - 1);
        compacted.forEach(item -> messages.add(item.deepCopy()));
        notifyProgress(listener, 100, totalMb, mbPerPercent);

        return new CompactionResult(originalBytes, originalCount, compacted.size(), compactedFile, backupFile);
    }

    private static void notifyProgress(ProgressListener listener, int percent, double totalMb, double perPercent) {
        if (listener != null) listener.onProgress(percent, totalMb, perPercent);
    }

    private void save() {
        try {
            Files.createDirectories(file.getParent());
            Path temp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(temp, gson.toJson(messages), StandardCharsets.UTF_8);
            moveReplace(temp, file);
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
