package dev.gptid;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;
import java.util.UUID;

public final class AiToolExecutor {
    private AiToolExecutor() {}

    /** Accept only a single JSON object (or a single fenced JSON object) as a tool call. */
    public static Optional<JsonObject> findToolCall(String response) {
        if (response == null || response.isBlank()) return Optional.empty();
        String candidate = response.trim();
        if (candidate.startsWith("```")) {
            int firstNewline = candidate.indexOf('\n');
            int lastFence = candidate.lastIndexOf("```");
            if (firstNewline < 0 || lastFence <= firstNewline) return Optional.empty();
            candidate = candidate.substring(firstNewline + 1, lastFence).trim();
        }
        if (!candidate.startsWith("{") || !candidate.endsWith("}")) return Optional.empty();

        try {
            JsonElement parsed = JsonParser.parseString(candidate);
            if (!parsed.isJsonObject()) return Optional.empty();
            JsonObject object = parsed.getAsJsonObject();
            if (!object.has("tool") || !object.get("tool").isJsonPrimitive()
                || !object.get("tool").getAsJsonPrimitive().isString()) return Optional.empty();
            return Optional.of(object);
        } catch (RuntimeException ignored) {
            return Optional.empty();
        }
    }

    public static String execute(MinecraftServer server, ServerPlayer player, UUID playerId,
                                 String playerName, JsonObject request, MemoryStore memory) {
        String tool = request.get("tool").getAsString();
        try {
            return switch (tool) {
                case "player_info" -> playerInfo(player);
                case "memory_remember" -> memoryRemember(playerId, playerName, request, memory);
                case "memory_recall" -> memoryRecall(playerId, request, memory);
                case "memory_forget" -> memoryForget(playerId, request, memory);
                case "minecraft_command" -> runMinecraftCommand(server, player, request);
                default -> "Tool error: unknown tool '" + tool +
                    "'. Available tools: player_info, memory_remember, memory_recall, memory_forget, minecraft_command.";
            };
        } catch (Exception exception) {
            return "Tool error while running " + tool + ": " +
                (exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage());
        }
    }

    private static String playerInfo(ServerPlayer player) {
        if (player == null) return "Tool error: the player is no longer online.";
        return "Player: " + player.getName().getString()
            + "; position: " + player.getBlockX() + ", " + player.getBlockY() + ", " + player.getBlockZ()
            + "; dimension: " + player.level().dimension()
            + "; health: " + player.getHealth() + "/" + player.getMaxHealth();
    }

    private static String memoryRemember(UUID playerId, String playerName, JsonObject request, MemoryStore memory) {
        if (!request.has("key") || !request.has("value")) {
            return "Memory error: memory_remember requires string fields 'key' and 'value'.";
        }
        return memory.remember(playerId, playerName,
            request.get("key").getAsString(), request.get("value").getAsString());
    }

    private static String memoryRecall(UUID playerId, JsonObject request, MemoryStore memory) {
        String key = request.has("key") ? request.get("key").getAsString() : null;
        return memory.recall(playerId, key);
    }

    private static String memoryForget(UUID playerId, JsonObject request, MemoryStore memory) {
        if (!request.has("key")) return "Memory error: memory_forget requires a 'key'.";
        return memory.forget(playerId, request.get("key").getAsString());
    }

    private static String runMinecraftCommand(MinecraftServer server, ServerPlayer player, JsonObject request) {
        if (player == null) return "Tool error: the player is no longer online.";
        if (!request.has("command") || !request.get("command").isJsonPrimitive()) {
            return "Tool error: minecraft_command requires a string 'command' argument.";
        }

        String command = request.get("command").getAsString().trim();
        if (command.startsWith("/")) command = command.substring(1).trim();
        if (command.isEmpty()) return "Tool error: command was empty.";
        if (command.length() > 2048) return "Tool error: command exceeded the 2048-character limit.";

        server.getCommands().performPrefixedCommand(
            player.createCommandSourceStack().withSuppressedOutput(),
            Commands.trimOptionalPrefix(command)
        );
        return "Command was dispatched using " + player.getName().getString() +
            "'s normal permission level. The command output is suppressed, so do not claim success without independent evidence: " +
            command;
    }
}
