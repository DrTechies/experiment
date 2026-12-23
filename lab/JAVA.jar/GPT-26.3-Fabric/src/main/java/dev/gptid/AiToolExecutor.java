package dev.gptid;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;
import java.util.UUID;
import java.nio.file.Path;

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

    public static boolean isAsyncTool(JsonObject request) {
        if (request == null || !request.has("tool")) return false;
        String tool = request.get("tool").getAsString();
        return tool.equals("modrinth_search") || tool.equals("modrinth_install")
            || tool.equals("world_icon_update");
    }

    public static String execute(MinecraftServer server, ServerPlayer player, UUID playerId,
                                 String playerName, JsonObject request, MemoryStore memory,
                                 Path gameDirectory, Path activeWorld) {
        String tool = request.get("tool").getAsString();
        try {
            return switch (tool) {
                case "player_info" -> playerInfo(player);
                case "memory_remember" -> memoryRemember(playerId, playerName, request, memory);
                case "memory_recall" -> memoryRecall(playerId, request, memory);
                case "memory_forget" -> memoryForget(playerId, request, memory);
                case "minecraft_command" -> runMinecraftCommand(server, player, request);
                case "minecraft_build" -> runMinecraftBuild(server, player, request);
                case "modrinth_search" -> ModrinthManager.search(requiredString(request, "query"),
                    optionalString(request, "kind", "mod"));
                case "modrinth_install" -> ModrinthManager.install(requiredString(request, "project_id"),
                    requiredString(request, "kind"), optionalString(request, "version_id", ""), gameDirectory);
                case "world_icon_update" -> ModrinthManager.updateWorldIcon(activeWorld, requiredString(request, "query"));
                default -> "Tool error: unknown tool '" + tool +
                    "'. Available tools: player_info, memory_remember, memory_recall, memory_forget, minecraft_command, minecraft_build, modrinth_search, modrinth_install, world_icon_update.";
            };
        } catch (Exception exception) {
            return "Tool error while running " + tool + ": " +
                (exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage());
        }
    }

    private static String requiredString(JsonObject request, String key) {
        if (!request.has(key) || !request.get(key).isJsonPrimitive()
            || !request.get(key).getAsJsonPrimitive().isString()
            || request.get(key).getAsString().isBlank()) {
            throw new IllegalArgumentException("Missing or invalid string field '" + key + "'.");
        }
        return request.get(key).getAsString().trim();
    }

    private static String optionalString(JsonObject request, String key, String fallback) {
        return request.has(key) && request.get(key).isJsonPrimitive()
            ? request.get(key).getAsString() : fallback;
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
        if (command.isEmpty() || command.length() > 2048
            || command.contains("\n") || command.contains("\r") || command.contains(";")) {
            return "Tool error: provide exactly one command of at most 2048 characters.";
        }

        CommandOutcome outcome = dispatchMinecraftCommand(server, player, command);
        return "Minecraft command success=" + outcome.successful() + ", result=" + outcome.result()
            + ": " + command + ". Normal Minecraft command feedback was sent directly to the player. "
            + (outcome.successful() && outcome.result() > 0
                ? "The command reported a positive result."
                : "The command did not report a positive result; do not claim it worked.");
    }

    /**
     * Runs a small batch of separate Minecraft commands for construction requests.
     * Every command still uses the player's normal command source and permissions.
     */
    private static String runMinecraftBuild(MinecraftServer server, ServerPlayer player, JsonObject request) {
        if (player == null) return "Tool error: the player is no longer online.";
        if (!request.has("commands") || !request.get("commands").isJsonArray()) {
            return "Tool error: minecraft_build requires a JSON array named 'commands'.";
        }
        JsonArray commands = request.getAsJsonArray("commands");
        if (commands.size() < 1 || commands.size() > 16) {
            return "Tool error: a build must contain between 1 and 16 commands.";
        }

        StringBuilder report = new StringBuilder("Build command results:");
        int successes = 0;
        for (int i = 0; i < commands.size(); i++) {
            JsonElement element = commands.get(i);
            if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) {
                return "Tool error: every entry in commands must be a string.";
            }
            String command = element.getAsString().trim();
            if (command.startsWith("/")) command = command.substring(1).trim();
            if (command.isEmpty() || command.length() > 2048
                || command.contains("\n") || command.contains("\r") || command.contains(";")) {
                return "Tool error: command " + (i + 1) + " is empty, too long, or contains multiple commands.";
            }
            CommandOutcome outcome = dispatchMinecraftCommand(server, player, command);
            if (outcome.successful() && outcome.result() > 0) successes++;
            report.append("\n").append(i + 1).append(". success=").append(outcome.successful())
                .append(", result=").append(outcome.result()).append(": ").append(command);
        }
        report.append("\nSummary: ").append(successes).append("/").append(commands.size())
            .append(" commands reported a positive result. Vanilla command feedback was sent to the player.");
        return report.toString();
    }
    private record CommandOutcome(boolean successful, int result) {}

    /** CommandSourceStack exposes completion through this callback in Minecraft 26.3. */
    private static CommandOutcome dispatchMinecraftCommand(MinecraftServer server, ServerPlayer player,
                                                           String command) {
        int[] result = {-1};
        boolean[] successful = {false};
        var source = player.createCommandSourceStack().withCallback((completed, value) -> {
            successful[0] = completed;
            result[0] = value;
        });
        server.getCommands().performPrefixedCommand(source, Commands.trimOptionalPrefix(command));
        return new CommandOutcome(successful[0], result[0]);
    }

}
