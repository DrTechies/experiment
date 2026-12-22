package dev.gptid;

import com.google.gson.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

/**
 * Durable, per-player long-term memory, separate from the chronological chat transcript.
 * Memory is only changed through explicit memory tools, not by silently extracting every message.
 */
public final class MemoryStore {
    private final Path file;
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
    private final JsonObject root = new JsonObject();
    private final JsonObject players = new JsonObject();

    public MemoryStore(Path file) {
        this.file = file;
        try {
            Files.createDirectories(file.getParent());
            if (Files.isRegularFile(file)) {
                JsonElement parsed = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
                if (parsed.isJsonObject()) {
                    JsonObject saved = parsed.getAsJsonObject();
                    if (saved.has("players") && saved.get("players").isJsonObject()) {
                        saved.getAsJsonObject("players").entrySet().forEach(entry ->
                            players.add(entry.getKey(), entry.getValue().deepCopy()));
                    }
                }
            }
        } catch (Exception exception) {
            try {
                if (Files.exists(file)) {
                    Files.copy(file, file.resolveSibling("memory-corrupt-" +
                        UUID.randomUUID().toString().replace("-", "") + ".json.bak"),
                        StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (Exception backupError) {
                throw new IllegalStateException("Unable to recover long-term memory.", backupError);
            }
        }
        root.addProperty("schema_version", 1);
        root.add("players", players);
        save();
    }

    public synchronized String remember(UUID playerId, String playerName, String key, String value) {
        if (playerId == null) return "Memory error: player identity is unavailable.";
        String cleanKey = clean(key, 80);
        String cleanValue = clean(value, 1200);
        if (cleanKey.isBlank() || cleanValue.isBlank()) {
            return "Memory error: both key and value must contain text.";
        }
        if (containsSensitiveContent(cleanKey) || containsSensitiveContent(cleanValue)) {
            return "Memory error: credentials, access tokens, private keys, and recovery codes are not saved.";
        }

        JsonObject player = playerObject(playerId, playerName);
        JsonArray facts = player.getAsJsonArray("facts");
        String normalized = normalize(cleanKey);
        JsonObject existing = null;
        for (JsonElement element : facts) {
            if (element.isJsonObject()) {
                JsonObject fact = element.getAsJsonObject();
                if (fact.has("key") && normalize(fact.get("key").getAsString()).equals(normalized)) {
                    existing = fact;
                    break;
                }
            }
        }

        String now = Instant.now().toString();
        if (existing == null) {
            if (facts.size() >= 100) facts.remove(0);
            existing = new JsonObject();
            existing.addProperty("key", cleanKey);
            existing.addProperty("created_at", now);
            facts.add(existing);
        }
        existing.addProperty("value", cleanValue);
        existing.addProperty("updated_at", now);
        save();
        return "Saved persistent memory '" + cleanKey + "'.";
    }

    public synchronized String recall(UUID playerId, String key) {
        JsonObject player = getPlayer(playerId);
        if (player == null || !player.has("facts")) return "No saved memories yet.";
        JsonArray facts = player.getAsJsonArray("facts");
        if (key == null || key.isBlank()) {
            if (facts.isEmpty()) return "No saved memories yet.";
            StringBuilder result = new StringBuilder("Saved memories:");
            for (JsonElement element : facts) {
                JsonObject fact = element.getAsJsonObject();
                result.append("\n- ").append(fact.get("key").getAsString())
                    .append(": ").append(fact.get("value").getAsString());
            }
            return result.toString();
        }

        String normalized = normalize(key);
        for (JsonElement element : facts) {
            JsonObject fact = element.getAsJsonObject();
            if (fact.has("key") && normalize(fact.get("key").getAsString()).equals(normalized)) {
                return fact.get("key").getAsString() + ": " + fact.get("value").getAsString();
            }
        }
        return "No saved memory matches '" + clean(key, 80) + "'.";
    }

    public synchronized String forget(UUID playerId, String key) {
        JsonObject player = getPlayer(playerId);
        if (player == null || !player.has("facts")) return "There are no saved memories to remove.";
        String normalized = normalize(key);
        JsonArray facts = player.getAsJsonArray("facts");
        for (int i = facts.size() - 1; i >= 0; i--) {
            JsonObject fact = facts.get(i).getAsJsonObject();
            if (fact.has("key") && normalize(fact.get("key").getAsString()).equals(normalized)) {
                String removed = fact.get("key").getAsString();
                facts.remove(i);
                save();
                return "Forgot saved memory '" + removed + "'.";
            }
        }
        return "No saved memory matches '" + clean(key, 80) + "'.";
    }

    public synchronized String promptContext(UUID playerId) {
        JsonObject player = getPlayer(playerId);
        if (player == null || !player.has("facts") || player.getAsJsonArray("facts").isEmpty()) {
            return "No long-term facts have been saved for this player yet. Do not invent any.";
        }
        StringBuilder result = new StringBuilder();
        for (JsonElement element : player.getAsJsonArray("facts")) {
            JsonObject fact = element.getAsJsonObject();
            if (fact.has("key") && fact.has("value")) {
                result.append("- ").append(fact.get("key").getAsString())
                    .append(": ").append(fact.get("value").getAsString()).append('\n');
            }
            if (result.length() > 8000) {
                result.append("- [Additional saved memory omitted to fit the context limit]\n");
                break;
            }
        }
        return result.toString().trim();
    }

    private JsonObject playerObject(UUID playerId, String playerName) {
        String id = playerId.toString();
        JsonObject player = getPlayer(playerId);
        if (player == null) {
            player = new JsonObject();
            player.addProperty("player_name", playerName == null ? "Unknown player" : playerName);
            player.add("facts", new JsonArray());
            players.add(id, player);
        } else if (playerName != null && !playerName.isBlank()) {
            player.addProperty("player_name", playerName);
        }
        return player;
    }

    private JsonObject getPlayer(UUID playerId) {
        if (playerId == null || !players.has(playerId.toString())
            || !players.get(playerId.toString()).isJsonObject()) return null;
        return players.getAsJsonObject(playerId.toString());
    }

    private void save() {
        try {
            Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(temporary, gson.toJson(root), StandardCharsets.UTF_8);
            try {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to save persistent memory to " + file, exception);
        }
    }

    private static boolean containsSensitiveContent(String value) {
        String normalized = value == null ? "" : value.toLowerCase(Locale.ROOT)
            .replaceAll("[^a-z0-9]+", " ").trim();
        String[] markers = {
            "password", "passcode", "api key", "access token", "private key",
            "one time code", "recovery code", "credit card number", "bank account number"
        };
        for (String marker : markers) {
            if (normalized.contains(marker)) return true;
        }
        return false;
    }

    private static String normalize(String value) {
        return clean(value, 80).toLowerCase(Locale.ROOT);
    }

    private static String clean(String value, int limit) {
        if (value == null) return "";
        String result = value.replace('\u0000', ' ').trim();
        return result.length() > limit ? result.substring(0, limit) : result;
    }
}
