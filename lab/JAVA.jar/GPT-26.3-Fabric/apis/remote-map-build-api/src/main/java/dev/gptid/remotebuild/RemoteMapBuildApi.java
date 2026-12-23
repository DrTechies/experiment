package dev.gptid.remotebuild;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Public build bridge used by GPT Dimension. Commands use the requesting player's
 * actual command source and permission level; the API never elevates permissions.
 */
public final class RemoteMapBuildApi {
    private static final int MAX_COMMANDS = 4096;
    private static final int MAX_COMMAND_LENGTH = 2048;

    private RemoteMapBuildApi() {}

    /** Entry point for the main mod's minecraft_build and remote_map_build tools. */
    public static String execute(MinecraftServer server, ServerPlayer player, JsonObject request) {
        if (server == null || player == null || player.isRemoved()) {
            return "Build API error: the requesting player is no longer online.";
        }
        String kind = request.has("kind") ? request.get("kind").getAsString() : "commands";
        return switch (kind) {
            case "commands", "structure", "blueprint", "minigame" ->
                executeCommands(server, player, request.getAsJsonArray("commands"));
            case "pixel_map" -> buildPixelMap(server, player, request);
            default -> "Build API error: unsupported build kind '" + kind + "'.";
        };
    }

    /** Executes a validated batch of separate Minecraft commands and captures each result. */
    public static String executeCommands(MinecraftServer server, ServerPlayer player, JsonArray commands) {
        if (commands == null || commands.isEmpty() || commands.size() > MAX_COMMANDS) {
            return "Build API error: provide 1 to " + MAX_COMMANDS + " commands.";
        }
        StringBuilder report = new StringBuilder("Remote Map Build API results:");
        int successes = 0;
        int failures = 0;

        for (int index = 0; index < commands.size(); index++) {
            JsonElement entry = commands.get(index);
            if (!entry.isJsonPrimitive() || !entry.getAsJsonPrimitive().isString()) {
                return "Build API error: command " + (index + 1) + " must be a string.";
            }
            String command = normalizeCommand(entry.getAsString());
            if (command == null) return "Build API error: command " + (index + 1)
                + " is empty, too long, or contains a second command.";

            int[] result = {-1};
            boolean[] completed = {false};
            var source = player.createCommandSourceStack().withCallback((success, value) -> {
                completed[0] = success;
                result[0] = value;
            });
            server.getCommands().performPrefixedCommand(source, Commands.trimOptionalPrefix(command));
            if (completed[0] && result[0] > 0) successes++;
            else failures++;
            report.append("\n").append(index + 1)
                .append(". success=").append(completed[0])
                .append(", result=").append(result[0])
                .append(": ").append(command);
        }

        report.append("\nSummary: ").append(successes).append("/")
            .append(commands.size()).append(" commands reported a positive result. ")
            .append(failures).append(" failed. Player permission checks were preserved.");
        return report.toString();
    }

    /**
     * Builds a vertical pixel map from rows of palette keys. Maximum 64x64.
     * Each row is a string; palette maps a single character to a block id.
     */
    public static String buildPixelMap(MinecraftServer server, ServerPlayer player, JsonObject request) {
        if (!(player.level() instanceof ServerLevel level)) return "Pixel-map error: server world unavailable.";
        if (!request.has("rows") || !request.get("rows").isJsonArray()
            || !request.has("palette") || !request.get("palette").isJsonObject()) {
            return "Pixel-map error: expected 'rows' array and 'palette' object.";
        }
        JsonArray rows = request.getAsJsonArray("rows");
        JsonObject palette = request.getAsJsonObject("palette");
        if (rows.isEmpty() || rows.size() > 64) return "Pixel-map error: map must be 1 to 64 rows.";
        int width = -1;
        for (JsonElement row : rows) {
            if (!row.isJsonPrimitive() || !row.getAsJsonPrimitive().isString()) {
                return "Pixel-map error: every row must be a string.";
            }
            int size = row.getAsString().length();
            if (size < 1 || size > 64 || (width >= 0 && width != size)) {
                return "Pixel-map error: rows must have equal widths from 1 to 64 characters.";
            }
            width = size;
        }

        int distance = request.has("distance") ? request.get("distance").getAsInt() : 8;
        distance = Math.max(4, Math.min(48, distance));
        Direction forward = player.getDirection().getOpposite();
        Direction right = forward.getClockWise();
        BlockPos origin = player.blockPosition().relative(forward, distance)
            .relative(right, -width / 2);

        JsonArray commands = new JsonArray();
        List<String> unknown = new ArrayList<>();
        for (int rowIndex = 0; rowIndex < rows.size(); rowIndex++) {
            String row = rows.get(rowIndex).getAsString();
            for (int column = 0; column < width; column++) {
                String key = String.valueOf(row.charAt(column));
                if (!palette.has(key)) continue;
                String block = palette.get(key).getAsString();
                if (!block.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) {
                    unknown.add(key);
                    continue;
                }
                BlockPos pos = origin.relative(right, column)
                    .above(rows.size() - rowIndex - 1);
                commands.add("setblock " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " " + block);
            }
        }
        if (!unknown.isEmpty()) return "Pixel-map error: invalid palette block ids for keys " + String.join(",", unknown);
        if (commands.isEmpty()) return "Pixel-map error: the palette produced no blocks.";
        return executeCommands(server, player, commands);
    }

    private static String normalizeCommand(String raw) {
        if (raw == null) return null;
        String value = raw.trim();
        if (value.startsWith("/")) value = value.substring(1).trim();
        if (value.isEmpty() || value.length() > MAX_COMMAND_LENGTH
            || value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0 || value.indexOf(';') >= 0) return null;
        return value;
    }
}
