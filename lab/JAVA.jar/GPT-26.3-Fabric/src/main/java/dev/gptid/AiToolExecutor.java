package dev.gptid;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;

public final class AiToolExecutor {
    private AiToolExecutor() {}

    public static Optional<JsonObject> findToolCall(String response) {
        if (response == null || response.isBlank()) return Optional.empty();

        String candidate = response.trim();
        if (candidate.startsWith("```")) {
            int firstNewline = candidate.indexOf('\n');
            int lastFence = candidate.lastIndexOf("```");
            if (firstNewline >= 0 && lastFence > firstNewline) {
                candidate = candidate.substring(firstNewline + 1, lastFence).trim();
            }
        }

        int start = candidate.indexOf('{');
        int end = candidate.lastIndexOf('}');
        if (start < 0 || end <= start) return Optional.empty();

        try {
            JsonElement parsed = JsonParser.parseString(candidate.substring(start, end + 1));
            if (!parsed.isJsonObject()) return Optional.empty();
            JsonObject object = parsed.getAsJsonObject();
            if (!object.has("tool") || !object.get("tool").isJsonPrimitive()) return Optional.empty();
            return Optional.of(object);
        } catch (RuntimeException ignored) {
            return Optional.empty();
        }
    }

    public static String execute(MinecraftServer server, ServerPlayer player, JsonObject request) {
        String tool = request.get("tool").getAsString();
        try {
            return switch (tool) {
                case "player_info" -> playerInfo(player);
                case "minecraft_command" -> runMinecraftCommand(server, player, request);
                default -> "Tool error: unknown tool '" + tool + "'. Available tools: player_info, minecraft_command.";
            };
        } catch (Exception exception) {
            return "Tool error while running " + tool + ": " +
                (exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage());
        }
    }

    private static String playerInfo(ServerPlayer player) {
        return "Player: " + player.getName().getString()
            + "; position: " + player.getBlockX() + ", " + player.getBlockY() + ", " + player.getBlockZ()
            + "; dimension: " + player.level().dimension()
            + "; health: " + player.getHealth() + "/" + player.getMaxHealth();
    }

    private static String runMinecraftCommand(MinecraftServer server, ServerPlayer player, JsonObject request) {
        if (!request.has("command") || !request.get("command").isJsonPrimitive()) {
            return "Tool error: minecraft_command requires a string 'command' argument.";
        }

        String command = request.get("command").getAsString().trim();
        if (command.startsWith("/")) command = command.substring(1).trim();
        if (command.isEmpty()) return "Tool error: command was empty.";
        if (command.length() > 2048) return "Tool error: command exceeded the 2048-character limit.";

        // The tool deliberately uses the requesting player's permissions; it never grants operator access.
        server.getCommands().performPrefixedCommand(
            player.createCommandSourceStack().withSuppressedOutput(),
            Commands.trimOptionalPrefix(command)
        );
        return "Minecraft command dispatched using the requesting player's normal permissions: " + command;
    }
}
