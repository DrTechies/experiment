package dev.smartbuilder;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;

public final class SmartBuilderMod implements ModInitializer {
    private static final String DEFAULT_ENDPOINT = "http://127.0.0.1:11434";
    private static final AtomicReference<String> MODEL = new AtomicReference<>("qwen4b");
    private static final HttpClient HTTP = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(5)).build();
    private static final Pattern BLOCK_ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    private static final int MAX_BLOCKS = 2048;
    private static final int MAX_HORIZONTAL = 32;
    private static final int MAX_VERTICAL = 24;

    private record Placement(int x, int y, int z, String block) {}

    @Override
    public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
            dispatcher.register(Commands.literal("smartbuilder")
                .executes(ctx -> {
                    ctx.getSource().sendSuccess(() -> Component.literal(
                        "SmartBuilder: /smartbuilder build <description> | model <ollama-model> | status"), false);
                    return 1;
                })
                .then(Commands.literal("status").executes(ctx -> {
                    ctx.getSource().sendSuccess(() -> Component.literal(
                        "SmartBuilder standalone | Ollama: " + DEFAULT_ENDPOINT + " | model: " + MODEL.get()), false);
                    return 1;
                }))
                .then(Commands.literal("model")
                    .then(Commands.argument("name", StringArgumentType.word()).executes(ctx -> {
                        String model = StringArgumentType.getString(ctx, "name").trim();
                        if (model.isBlank() || model.length() > 100) {
                            ctx.getSource().sendFailure(Component.literal("Invalid model name."));
                            return 0;
                        }
                        MODEL.set(model);
                        ctx.getSource().sendSuccess(() -> Component.literal("SmartBuilder model set to " + model), false);
                        return 1;
                    })))
                .then(Commands.literal("build")
                    .then(Commands.argument("description", StringArgumentType.greedyString()).executes(ctx -> {
                        ServerPlayer player = ctx.getSource().getPlayerOrException();
                        String description = StringArgumentType.getString(ctx, "description").trim();
                        if (description.isEmpty() || description.length() > 1200) {
                            ctx.getSource().sendFailure(Component.literal("Description must be 1–1200 characters."));
                            return 0;
                        }
                        startBuild(ctx.getSource().getServer(), player, description);
                        return 1;
                    })))
            ));
    }

    private static void startBuild(MinecraftServer server, ServerPlayer player, String description) {
        BlockPos origin = player.blockPosition();
        ServerLevel level = (ServerLevel) player.level();
        int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, origin.getX(), origin.getZ());
        BlockPos anchor = new BlockPos(origin.getX(), surfaceY, origin.getZ());
        String model = MODEL.get();
        player.sendSystemMessage(Component.literal("SmartBuilder: planning with Ollama model " + model + "..."));
        requestPlan(description, model).whenComplete((placements, error) -> server.execute(() -> {
            ServerPlayer online = server.getPlayerList().getPlayer(player.getUUID());
            if (online == null) return;
            if (error != null) {
                online.sendSystemMessage(Component.literal("SmartBuilder failed: " + rootMessage(error)));
                return;
            }
            if (online.level() != level) {
                online.sendSystemMessage(Component.literal("SmartBuilder cancelled: you changed dimensions while planning."));
                return;
            }
            int placed = 0;
            int skipped = 0;
            for (Placement placement : placements) {
                BlockPos target = anchor.offset(placement.x(), placement.y(), placement.z());
                if (!level.isInWorldBounds(target)) { skipped++; continue; }
                var existing = level.getBlockState(target);
                if (!existing.isAir() && !existing.canBeReplaced()) { skipped++; continue; }
                Identifier id = Identifier.parse(placement.block());
                Block block = BuiltInRegistries.BLOCK.get(id).map(reference -> reference.value()).orElse(Blocks.AIR);
                if (block == Blocks.AIR) { skipped++; continue; }
                if (level.setBlock(target, block.defaultBlockState(), Block.UPDATE_ALL)) placed++;
                else skipped++;
            }
            online.sendSystemMessage(Component.literal(
                "SmartBuilder finished: placed " + placed + " blocks; skipped " + skipped
                    + ". Anchor: " + anchor.getX() + " " + anchor.getY() + " " + anchor.getZ()));
        }));
    }

    private static CompletableFuture<List<Placement>> requestPlan(String description, String model) {
        JsonObject body = new JsonObject();
        body.addProperty("model", model);
        body.addProperty("stream", false);
        body.addProperty("format", "json");
        JsonArray messages = new JsonArray();
        JsonObject system = new JsonObject();
        system.addProperty("role", "system");
        system.addProperty("content", """
            You are SmartBuilder, a Minecraft construction planner. Return ONLY JSON:
            {"blocks":[{"x":0,"y":0,"z":0,"block":"minecraft:stone"}]}.
            Coordinates are relative to the ground-level anchor at the center of the build.
            Use only real vanilla Minecraft block IDs with the minecraft: namespace.
            Build a coherent, detailed structure with walls, floors, roof, windows, doors and tasteful details.
            Keep every coordinate within x/z -32..32 and y 0..24. Use at most 2048 block entries.
            Do not use air, command strings, functions, entities, NBT, block-entity data or modded blocks.
            Do not include markdown, explanations, or any fields other than blocks.
            """);
        JsonObject user = new JsonObject();
        user.addProperty("role", "user");
        user.addProperty("content", description);
        messages.add(system);
        messages.add(user);
        body.add("messages", messages);
        HttpRequest request = HttpRequest.newBuilder(URI.create(DEFAULT_ENDPOINT + "/api/chat"))
            .timeout(Duration.ofMinutes(3))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
            .build();
        return HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString())
            .thenApply(response -> {
                if (response.statusCode() < 200 || response.statusCode() >= 300)
                    throw new IllegalStateException("Ollama HTTP " + response.statusCode() + ": " + response.body());
                JsonObject root = JsonParser.parseString(response.body()).getAsJsonObject();
                String content = root.getAsJsonObject("message").get("content").getAsString();
                return parsePlan(content);
            });
    }

    static List<Placement> parsePlan(String json) {
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        JsonArray blocks = root.getAsJsonArray("blocks");
        if (blocks == null || blocks.isEmpty() || blocks.size() > MAX_BLOCKS)
            throw new IllegalArgumentException("Planner must return between 1 and " + MAX_BLOCKS + " blocks.");
        List<Placement> result = new ArrayList<>(blocks.size());
        for (var element : blocks) {
            JsonObject item = element.getAsJsonObject();
            int x = item.get("x").getAsInt();
            int y = item.get("y").getAsInt();
            int z = item.get("z").getAsInt();
            String block = item.get("block").getAsString().toLowerCase(Locale.ROOT);
            if (Math.abs(x) > MAX_HORIZONTAL || Math.abs(z) > MAX_HORIZONTAL
                || y < 0 || y > MAX_VERTICAL)
                throw new IllegalArgumentException("Planner exceeded the permitted build area.");
            if (!BLOCK_ID.matcher(block).matches() || !block.startsWith("minecraft:")
                || block.equals("minecraft:air") || block.equals("minecraft:structure_void")
                || block.equals("minecraft:command_block") || block.equals("minecraft:chain_command_block")
                || block.equals("minecraft:repeating_command_block"))
                throw new IllegalArgumentException("Planner returned a disallowed block ID: " + block);
            result.add(new Placement(x, y, z, block));
        }
        return List.copyOf(result);
    }

    private static String rootMessage(Throwable error) {
        Throwable cause = error;
        while (cause.getCause() != null) cause = cause.getCause();
        return cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
    }
}