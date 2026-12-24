package dev.gptid;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;

import java.lang.reflect.Method;
import java.util.Optional;

/**
 * Ollama-backed structure planner. The model proposes a compact list of vanilla
 * construction commands; this class validates the plan before handing it to the
 * separately installed Remote Map Build API.
 */
public final class SmartBuilder {
    private static final int MAX_COMMANDS = 1024;
    private static final int MAX_COMMAND_LENGTH = 2048;

    private SmartBuilder() {}

    public static boolean isBuildRequest(String input) {
        if (input == null || input.isBlank()) return false;
        String text = input.trim().toLowerCase(java.util.Locale.ROOT);
        if (text.matches("^(how|what|why|where|which|can i|could i|ideas|explain)\\b.*")) return false;
        return text.matches("^(please\\s+)?(build|make|create|construct|design)\\b.*")
            || text.matches("^(can|could|would) you (please )?(build|make|create|construct|design)\\b.*")
            || text.contains("build me ") || text.contains("make me ")
            || text.contains("create me ") || text.contains("construct me ");
    }

    /** Adds a machine-readable construction contract and a safe in-world anchor. */
    public static String plannerInstructions(ServerPlayer player, String request) {
        if (player == null || !(player.level() instanceof ServerLevel level)) return "";
        BlockPos forward = player.blockPosition().relative(player.getDirection(), 8);
        int groundY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
            forward.getX(), forward.getZ());
        BlockPos anchor = new BlockPos(forward.getX(), groundY, forward.getZ());
        return """

            SMARTBUILDER CONSTRUCTION MODE:
            The player's request is a direct order to build: %s
            Build anchor (ground-level block coordinates): x=%d, y=%d, z=%d.
            Player facing: %s. Use the anchor as the center/front reference and build nearby.
            Return ONLY one JSON object, with no prose or markdown:
            {"kind":"commands","commands":["fill x1 y1 z1 x2 y2 z2 minecraft:block","setblock x y z minecraft:block"]}
            Use only vanilla Minecraft block ids. Use compact fill commands for walls, floors and roofs;
            use setblock for doors, windows, stairs, lights, furniture and details. Include a complete,
            coherent structure with exterior, roof, interior rooms, windows, entrance and decoration.
            Keep the whole build within 24 blocks horizontally of the anchor and 32 blocks vertically.
            Do not clear, replace or destroy existing terrain/buildings. Do not use air as a fill target,
            and do not use commands other than fill, setblock, or clone. Do not include explanations.
            Keep the plan to at most %d commands, each at most %d characters.
            """.formatted(request, anchor.getX(), anchor.getY(), anchor.getZ(),
                player.getDirection().getName(), MAX_COMMANDS, MAX_COMMAND_LENGTH);
    }

    /** Parse and strictly validate the planner's JSON response. */
    public static Optional<JsonObject> parsePlan(String response, ServerPlayer player) {
        if (response == null || response.isBlank()) return Optional.empty();
        String candidate = response.trim();
        if (candidate.startsWith("```")) {
            int newline = candidate.indexOf('\n');
            int end = candidate.lastIndexOf("```");
            if (newline < 0 || end <= newline) return Optional.empty();
            candidate = candidate.substring(newline + 1, end).trim();
        }
        try {
            JsonElement parsed = JsonParser.parseString(candidate);
            if (!parsed.isJsonObject()) return Optional.empty();
            JsonObject plan = parsed.getAsJsonObject();
            String kind = plan.has("kind") && plan.get("kind").isJsonPrimitive()
                ? plan.get("kind").getAsString() : "commands";
            if (!kind.equals("commands") && !kind.equals("structure")
                && !kind.equals("blueprint") && !kind.equals("minigame")) return Optional.empty();
            if (!plan.has("commands") || !plan.get("commands").isJsonArray()) return Optional.empty();
            JsonArray commands = plan.getAsJsonArray("commands");
            if (commands.isEmpty() || commands.size() > MAX_COMMANDS) return Optional.empty();

            JsonArray validated = new JsonArray();
            for (JsonElement element : commands) {
                if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) return Optional.empty();
                String command = element.getAsString().trim();
                if (command.startsWith("/")) command = command.substring(1).trim();
                if (command.isEmpty() || command.length() > MAX_COMMAND_LENGTH
                    || command.indexOf('\n') >= 0 || command.indexOf('\r') >= 0
                    || command.indexOf(';') >= 0
                    || command.toLowerCase(java.util.Locale.ROOT).contains("minecraft:air")
                    || !command.matches("(?i)^(fill|setblock)\\s+.+$")) return Optional.empty();
                validated.add(command);
            }
            JsonObject safe = new JsonObject();
            safe.addProperty("kind", "commands");
            safe.add("commands", validated);
            return Optional.of(safe);
        } catch (RuntimeException ignored) {
            return Optional.empty();
        }
    }

    /** Runs only a validated plan through the required companion API. Must be called on the server thread. */
    public static String execute(ServerPlayer player, JsonObject plan) {
        if (player == null || player.isRemoved()) return "SmartBuilder: the player is no longer online.";
        try {
            Class<?> api = Class.forName("dev.gptid.remotebuild.RemoteMapBuildApi");
            Method execute = api.getMethod("execute",
                net.minecraft.server.MinecraftServer.class, ServerPlayer.class, JsonObject.class);
            Object result = execute.invoke(null, player.level().getServer(), player, plan);
            return result == null ? "SmartBuilder: the build API returned no result." : result.toString();
        } catch (ReflectiveOperationException error) {
            return "SmartBuilder could not reach the required Remote Map Build API: " + error.getMessage();
        }
    }
}
