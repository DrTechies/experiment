package dev.gptid;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;

import java.nio.file.Path;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

public final class GptDimension implements ModInitializer {
    public static final String MOD_ID = "gptid";
    private static final int MAX_TOOL_ROUNDS = 5;
    private static final int CHATGPT_RANGE_BLOCKS = 16;

    private static ChatStore store;
    private static ChatStore plannerStore;
    private static MemoryStore memory;
    private static Path dataRoot;

    private static final AtomicBoolean restartConfirmationPending = new AtomicBoolean(false);
    private static volatile Boolean restartAccepted = null;
    private static volatile UUID restartRequester = null;
    public static final String RESTART_MARKER = "[GPTID_INTERNAL_RESTART_NOW]";

    private static final ConcurrentHashMap<UUID, ConcurrentLinkedQueue<PendingQuestion>> pendingQuestions =
        new ConcurrentHashMap<>();
    private static final java.util.Set<UUID> activePlayers = ConcurrentHashMap.newKeySet();
    private static final ConcurrentHashMap<UUID, AtomicLong> SESSION_EPOCHS = new ConcurrentHashMap<>();
    private static final ConcurrentLinkedQueue<TypewriterTask> incomingTyping = new ConcurrentLinkedQueue<>();
    private static final ArrayDeque<TypewriterTask> typing = new ArrayDeque<>();
    private static final ConcurrentLinkedQueue<CompactionUpdate> compactionUpdates = new ConcurrentLinkedQueue<>();

    private record PendingQuestion(UUID playerId, String playerName, String dimension,
                                    String source, String text, long sessionEpoch) {}

    private static final class TypewriterTask {
        final UUID playerId;
        final int[] codePoints;
        final StringBuilder visible = new StringBuilder();
        int index;
        int tickDelay;

        TypewriterTask(UUID playerId, String text) {
            this.playerId = playerId;
            this.codePoints = text.codePoints().toArray();
        }
    }

    private record CompactionUpdate(UUID playerId, int percent, double totalMb,
                                    double mbPerPercent, String completionMessage) {}

    @Override
    public void onInitialize() {
        dataRoot = FabricLoader.getInstance().getGameDir().resolve("gptid");
        GptConfig.load();
        store = new ChatStore(dataRoot.resolve("chats").resolve("chat.json"));
        plannerStore = new ChatStore(dataRoot.resolve("chats").resolve("planning.json"));
        memory = new MemoryStore(dataRoot.resolve("chats").resolve("memory.json"));
        try {
            PromptFiles.ensure(dataRoot.resolve("prompts"));
        } catch (Exception exception) {
            throw new IllegalStateException("Could not create GPT Dimension prompt files.", exception);
        }
        ChatGptEntityTypes.register();
        FabricDefaultAttributeRegistry.register(ChatGptEntityTypes.CHATGPT, ChatGptEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(ChatGptEntityTypes.NONE, ChatGptEntity.createAttributes());
        GptPortalService.register(dataRoot);
        ServerTickEvents.END_SERVER_TICK.register(GptDimension::tickUiQueues);
        // CI runs the exact same entity construction test through a startup hook,
        // avoiding dependence on a Gradle console stdin pipe.
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            if (!"1".equals(System.getenv("GPTID_SMOKE"))) return;
            String failure = runEntitySmoke(server);
            if (failure == null) {
                System.out.println("[GPTID-SMOKE-PASS] gpt:gpt loaded; ChatGPT and invisible nothingness entities instantiated and spawned successfully.");
            } else {
                System.err.println("[GPTID-SMOKE-FAIL] " + failure);
            }
        });

        // Capture plain player chat only while ChatGPT is nearby. The message is stored before
        // it is sent to Ollama, then vanilla broadcast is cancelled to avoid a duplicate public message.
        ServerMessageEvents.ALLOW_CHAT_MESSAGE.register((message, sender, boundChatType) -> {
            if (!isNearChatGpt(sender)) return true;
            String question = message.decoratedContent().getString().trim();
            if (question.isEmpty()) return false;
            submitPrompt(((ServerLevel) sender.level()).getServer(), sender, question, "plain_chat");
            return false;
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
            dispatcher.register(Commands.literal("gptid")
                .executes(ctx -> { sendHelp(ctx.getSource()); return 1; })
                .then(Commands.literal("help").executes(ctx -> { sendHelp(ctx.getSource()); return 1; }))
                .then(Commands.literal("status").executes(ctx -> {
                    ctx.getSource().sendSuccess(() -> Component.literal(
                        "GPT Dimension: entity gptid:chatgpt; Ollama http://127.0.0.1:11434; model qwen2.5:0.5b; transcript "
                            + dataRoot.resolve("chats").resolve("chat.json")
                            + "; long-term memory " + dataRoot.resolve("chats").resolve("memory.json")
                            + "; prompts " + dataRoot.resolve("prompts")), false);
                    return 1;
                }))
                .then(Commands.literal("ollama")
                    .executes(ctx -> startOllamaSetup(ctx.getSource().getPlayerOrException(), ctx.getSource().getServer()))
                    .then(Commands.literal("check").executes(ctx ->
                        checkOllama(ctx.getSource().getPlayerOrException(), ctx.getSource().getServer())))
                    .then(Commands.literal("setup").executes(ctx ->
                        startOllamaSetup(ctx.getSource().getPlayerOrException(), ctx.getSource().getServer()))))
                .then(Commands.literal("dimension").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    if (!GptPortalService.toggleDimension(ctx.getSource().getServer(), player)) return 0;
                    ctx.getSource().sendSuccess(() -> Component.literal("Dimension travel complete."), false);
                    return 1;
                }))
                .then(Commands.literal("test").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    MinecraftServer server = ctx.getSource().getServer();
                    player.sendSystemMessage(Component.literal("GPT Dimension loaded: "
                        + (server.getLevel(GptPortalService.GPT_DIMENSION) != null)
                        + " | portal registered: " + (GptBlocks.GPT_PORTAL != null)));
                    player.sendSystemMessage(Component.literal("Chat log: "
                        + Files.exists(dataRoot.resolve("chats").resolve("chat.json"))
                        + " | memory: " + Files.exists(dataRoot.resolve("chats").resolve("memory.json"))
                        + " | prompts: " + Files.isDirectory(dataRoot.resolve("prompts"))));
                    UUID playerId = player.getUUID();
                    CompletableFuture<Boolean> ollamaCheck = OllamaClient.healthCheck();
                    CompletableFuture<Boolean> modrinthCheck = CompletableFuture.supplyAsync(ModrinthManager::healthCheck);
                    CompletableFuture.allOf(ollamaCheck, modrinthCheck).whenComplete((ignored, error) -> server.execute(() -> {
                        ServerPlayer online = server.getPlayerList().getPlayer(playerId);
                        if (online != null) {
                            online.sendSystemMessage(Component.literal("Ollama API: "
                                + (ollamaCheck.getNow(false) ? "available" : "unavailable")));
                            online.sendSystemMessage(Component.literal("Modrinth API: "
                                + (modrinthCheck.getNow(false) ? "available" : "unavailable")));
                        }
                    }));
                    return 1;
                }))
                .then(Commands.literal("smoke").executes(ctx -> {
                    String failure = runEntitySmoke(ctx.getSource().getServer());
                    if (failure != null) {
                        ctx.getSource().sendFailure(Component.literal("[GPTID-SMOKE-FAIL] " + failure));
                        return 0;
                    }
                    ctx.getSource().sendSuccess(() -> Component.literal(
                        "[GPTID-SMOKE-PASS] gpt:gpt loaded; ChatGPT and invisible nothingness entities spawned successfully."), false);
                    return 1;
                }))
                .then(Commands.literal("history").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    int count = store.messageCount(player.getUUID());
                    ctx.getSource().sendSuccess(() -> Component.literal(
                        "Saved transcript entries for you: " + count + ". File: "
                            + dataRoot.resolve("chats").resolve("chat.json")), false);
                    return 1;
                }))
                .then(Commands.literal("memory").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    ctx.getSource().sendSuccess(() -> Component.literal(
                        memory.recall(player.getUUID(), null)), false);
                    return 1;
                }))
                .then(Commands.literal("spawn")
                    .executes(ctx -> spawnRequested(ctx.getSource().getPlayerOrException(), "chatgpt"))
                    .then(Commands.argument("target", StringArgumentType.greedyString())
                        .executes(ctx -> spawnRequested(ctx.getSource().getPlayerOrException(),
                            StringArgumentType.getString(ctx, "target")))))
                .then(Commands.literal("compact").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    UUID playerId = player.getUUID();
                    MinecraftServer server = ctx.getSource().getServer();

                    player.sendSystemMessage(Component.literal("[ChatGPT]").withStyle(ChatFormatting.GREEN)
                        .append(Component.literal(" Used ID: Compact").withStyle(ChatFormatting.WHITE)));
                    CompletableFuture.supplyAsync(() -> {
                        try {
                            return store.compact((percent, totalMb, mbPerPercent) ->
                                compactionUpdates.add(new CompactionUpdate(playerId, percent, totalMb, mbPerPercent, null)));
                        } catch (Exception exception) {
                            throw new CompletionException(exception);
                        }
                    }).whenComplete((result, error) -> {
                        if (error != null) {
                            compactionUpdates.add(new CompactionUpdate(playerId, 0, 0, 0,
                                "Compaction failed: " + rootMessage(error)));
                        } else {
                            compactionUpdates.add(new CompactionUpdate(playerId, 100,
                                result.originalBytes() / (1024.0 * 1024.0),
                                result.originalBytes() / (1024.0 * 1024.0) / 100.0,
                                "Compaction complete. Saved " + result.compactedMessages() + " messages to "
                                    + result.compactedFile().getFileName()
                                    + (result.backupFile() == null ? "." : "; backup: " + result.backupFile().getFileName() + ".")));
                        }
                    });
                    ctx.getSource().sendSuccess(() -> Component.literal("Compaction started."), false);
                    return 1;
                }))
                .then(Commands.literal("ask")
                    .then(Commands.argument("message", StringArgumentType.greedyString())
                        .executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            submitPrompt(ctx.getSource().getServer(), player,
                                StringArgumentType.getString(ctx, "message"), "command");
                            return 1;
                        })))
                .then(Commands.literal("build")
                    .then(Commands.argument("description", StringArgumentType.greedyString())
                        .executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            submitPrompt(ctx.getSource().getServer(), player,
                                "Build this in Minecraft: " + StringArgumentType.getString(ctx, "description"), "smartbuilder");
                            return 1;
                        })))
                .then(Commands.literal("Y").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    if (!restartConfirmationPending.get() || !player.getUUID().equals(restartRequester)
                        || !restartConfirmationPending.compareAndSet(true, false)) {
                        ctx.getSource().sendFailure(Component.literal("There is no restart request waiting for you."));
                        return 0;
                    }
                    restartRequester = null;
                    restartAccepted = Boolean.TRUE;
                    player.sendSystemMessage(Component.literal("Restart accepted. Minecraft will close; reopen this instance in SKlauncher.")
                        .withStyle(ChatFormatting.GREEN));
                    player.sendSystemMessage(Component.literal(RESTART_MARKER));
                    return 1;
                }))
                .then(Commands.literal("N").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    if (!restartConfirmationPending.get() || !player.getUUID().equals(restartRequester)
                        || !restartConfirmationPending.compareAndSet(true, false)) {
                        ctx.getSource().sendFailure(Component.literal("There is no restart request waiting for you."));
                        return 0;
                    }
                    restartRequester = null;
                    restartAccepted = Boolean.FALSE;
                    player.sendSystemMessage(Component.literal("Restart declined. Installed files remain in place."));
                    return 1;
                }))
            )
        );
    }

    private static int checkOllama(ServerPlayer player, MinecraftServer server) {
        player.sendSystemMessage(Component.literal("[ChatGPT] Checking the required Ollama API companion..."));
        UUID playerId = player.getUUID();
        OllamaClient.checkOllama().whenComplete((status, error) -> server.execute(() -> {
            ServerPlayer online = server.getPlayerList().getPlayer(playerId);
            if (online == null) return;
            online.sendSystemMessage(Component.literal(error == null ? status
                : "Ollama check failed: " + rootMessage(error)));
        }));
        return 1;
    }

    private static int startOllamaSetup(ServerPlayer player, MinecraftServer server) {
        player.sendSystemMessage(Component.literal(
            "[ChatGPT] Calling the Ollama API companion to check/install/start Ollama and pull the selected model."));
        UUID playerId = player.getUUID();
        OllamaClient.setupOllama().whenComplete((status, error) -> server.execute(() -> {
            ServerPlayer online = server.getPlayerList().getPlayer(playerId);
            if (online == null) return;
            String message = error == null ? status : "Ollama setup failed: " + rootMessage(error);
            online.sendSystemMessage(Component.literal(message).withStyle(
                error == null && status != null && status.startsWith("READY:")
                    ? ChatFormatting.GREEN : ChatFormatting.RED));
        }));
        return 1;
    }

    private static int spawnRequested(ServerPlayer player, String requestedTarget) {
        GptSpawnTarget.Kind target = GptSpawnTarget.parse(requestedTarget);
        if (target == GptSpawnTarget.Kind.PORTAL) {
            if (!GptPortalService.spawnPortal(player)) {
                player.sendSystemMessage(Component.literal("Could not place the portal here."));
                return 0;
            }
            player.sendSystemMessage(Component.literal(
                "Spawned an active checkerboard GPT portal in front of you.").withStyle(ChatFormatting.GREEN));
            return 1;
        }
        if (target == GptSpawnTarget.Kind.UNKNOWN) {
            player.sendSystemMessage(Component.literal(
                "Unknown target. Try portal, chatgpt, gpt, ai, me, steve, agent, artificial intelligence, or none.")
                .withStyle(ChatFormatting.RED));
            return 0;
        }

        boolean nothingness = target == GptSpawnTarget.Kind.NONE;
        ServerLevel level = (ServerLevel) player.level();
        Vec3 position = player.position().add(player.getLookAngle().scale(2.0));
        ChatGptEntity entity = (nothingness ? ChatGptEntityTypes.NONE : ChatGptEntityTypes.CHATGPT)
            .create(level, EntitySpawnReason.COMMAND);
        if (entity == null) {
            player.sendSystemMessage(Component.literal("Could not create the requested entity."));
            return 0;
        }
        entity.setPos(position.x, position.y, position.z);
        if (!level.addFreshEntity(entity)) {
            player.sendSystemMessage(Component.literal("Could not add the requested entity to this world."));
            return 0;
        }
        player.sendSystemMessage(Component.literal(nothingness
            ? "Spawned gptid:none (invisible nothingness)." : "Spawned ChatGPT.").withStyle(ChatFormatting.GREEN));
        return 1;
    }

    private static boolean isNearChatGpt(ServerPlayer player) {
        ServerLevel level = (ServerLevel) player.level();
        double rangeSquared = CHATGPT_RANGE_BLOCKS * CHATGPT_RANGE_BLOCKS;
        return !level.getEntitiesOfClass(ChatGptEntity.class,
            player.getBoundingBox().inflate(CHATGPT_RANGE_BLOCKS),
            entity -> entity.getType() == ChatGptEntityTypes.CHATGPT
                && entity.distanceToSqr(player) <= rangeSquared).isEmpty();
    }

    private static void submitPrompt(MinecraftServer server, ServerPlayer player, String question, String source) {
        if (question == null || question.isBlank()) return;
        String cleanQuestion = question.trim();
        if (cleanQuestion.length() > 8000) {
            player.sendSystemMessage(Component.literal("[ChatGPT] Message is too long (maximum 8000 characters)."));
            return;
        }

        long sessionEpoch = SESSION_EPOCHS.computeIfAbsent(player.getUUID(), ignored -> new AtomicLong()).get();
        PendingQuestion pending = new PendingQuestion(
            player.getUUID(), player.getName().getString(),
            player.level().dimension().toString(), source, cleanQuestion, sessionEpoch
        );
        pendingQuestions.computeIfAbsent(player.getUUID(), ignored -> new ConcurrentLinkedQueue<>()).add(pending);
        player.sendSystemMessage(Component.literal("[You] ").withStyle(ChatFormatting.AQUA)
            .append(Component.literal(cleanQuestion).withStyle(ChatFormatting.WHITE)));
        sendActionBar(player, Component.literal("[ChatGPT] Preparing the selected AI provider...")
            .withStyle(ChatFormatting.GREEN));
        startNextQuestion(server, player.getUUID());
    }

    /** Serializes each player's prompts so transcripts are replayed in the same order they were sent. */
    private static void startNextQuestion(MinecraftServer server, UUID playerId) {
        if (!activePlayers.add(playerId)) return;
        ConcurrentLinkedQueue<PendingQuestion> queue = pendingQuestions.get(playerId);
        PendingQuestion pending = queue == null ? null : queue.poll();
        if (pending == null) {
            activePlayers.remove(playerId);
            pendingQuestions.remove(playerId);
            return;
        }
        if (!isCurrentSession(pending)) {
            activePlayers.remove(playerId);
            startNextQuestion(server, playerId);
            return;
        }

        store.append("user", pending.text(), pending.playerId(), pending.playerName(),
            pending.dimension(), pending.source(), null);

        String explicitNote = extractExplicitMemoryNote(pending.text());
        if (explicitNote != null) {
            String reply;
            if (containsSecretRequest(explicitNote)) {
                reply = "I can't save passwords, authentication tokens, or private secrets as memory.";
            } else {
                String key = "Player note " + UUID.randomUUID().toString().substring(0, 8);
                reply = memory.remember(pending.playerId(), pending.playerName(), key, explicitNote)
                    + " I'll use it as context in future conversations.";
            }
            finishAssistantReply(server, pending, reply);
            return;
        }

        if (asksForMemoryList(pending.text())) {
            finishAssistantReply(server, pending, memory.recall(pending.playerId(), null));
            return;
        }

        runPlanningThenExecute(server, pending);
    }

    /**
     * Runs a separate planner conversation before execution. The planner returns a
     * concise action plan only; it never produces a player-facing answer or hidden
     * chain-of-thought. Its transcript is stored separately in planning.json.
     */
    private static void runPlanningThenExecute(MinecraftServer server, PendingQuestion pending) {
        GptConfig config = GptConfig.current();

        // None is deliberately the default. Deterministic in-game house building may
        // still run; all general AI calls wait until the player selects a provider.
        if (config.provider == GptConfig.Provider.NONE) {
            if (tryBuildRequestedHouse(server, pending)) return;
            finishAssistantReply(server, pending,
                "No AI provider is selected yet. Open /gptid-config, choose Ollama, an OpenAI-compatible API, or llama.cpp, configure it, then Save and exit.");
            return;
        }

        if (!config.planningEnabled) {
            if (tryBuildRequestedHouse(server, pending)) return;
            requestAssistantReply(server, pending, 0, "");
            return;
        }

        ServerPlayer player = server.getPlayerList().getPlayer(pending.playerId());
        if (player != null) setCompanionAnimation(player, 1);
        plannerStore.append("user", pending.text(), pending.playerId(), pending.playerName(),
            pending.dimension(), "planner_input", null);

        String plannerPrompt = PromptFiles.loadPlanning(dataRoot.resolve("prompts"));
        ServerPlayer plannerPlayer = server.getPlayerList().getPlayer(pending.playerId());
        if (SmartBuilder.isBuildRequest(pending.text())) {
            plannerPrompt += SmartBuilder.plannerInstructions(plannerPlayer, pending.text());
        }
        String memoryPrompt = memory.promptContext(pending.playerId());
        JsonArray planningHistory = plannerStore.snapshot(pending.playerId());
        OllamaClient.askPlanner(plannerPrompt, memoryPrompt, planningHistory).whenComplete((plan, error) ->
            server.execute(() -> {
                if (!isCurrentSession(pending)) return;
                String result = error == null ? plan : "Planning service failed: " + rootMessage(error);
                if (isProviderFailure(result)) {
                    finishAssistantReply(server, pending, result == null || result.isBlank()
                        ? "The planner returned an empty plan. Check the provider configuration and try again."
                        : result);
                    return;
                }

                String safePlan = result.trim();
                int planLimit = SmartBuilder.isBuildRequest(pending.text()) ? 48000 : 4000;
                if (safePlan.length() > planLimit) safePlan = safePlan.substring(0, planLimit);
                plannerStore.append("assistant", safePlan, pending.playerId(), pending.playerName(),
                    pending.dimension(), "planner_summary", null);

                if (SmartBuilder.isBuildRequest(pending.text())) {
                    ServerPlayer builder = server.getPlayerList().getPlayer(pending.playerId());
                    Optional<com.google.gson.JsonObject> parsedPlan = SmartBuilder.parsePlan(safePlan);
                    if (builder == null) return;
                    if (parsedPlan.isEmpty()) {
                        finishAssistantReply(server, pending,
                            "SmartBuilder could not validate Ollama's construction plan. Please ask again with a more specific building description.");
                        return;
                    }
                    setCompanionAnimation(builder, 2);
                    String buildResult = SmartBuilder.execute(builder, parsedPlan.get());
                    finishAssistantReply(server, pending, buildResult);
                    return;
                }

                if (tryBuildRequestedHouse(server, pending)) return;
                requestAssistantReply(server, pending, 0, safePlan);
            }));
    }

    private static boolean isProviderFailure(String message) {
        if (message == null || message.isBlank()) return true;
        String value = message.trim().toLowerCase(Locale.ROOT);
        return value.startsWith("error:")
            || value.startsWith("no ai provider selected")
            || value.startsWith("ollama setup failed")
            || value.startsWith("ollama is unavailable")
            || value.startsWith("ollama api is not responding")
            || value.startsWith("ollama is not running")
            || value.startsWith("ollama model ")
            || value.startsWith("ollama chat request failed")
            || value.startsWith("ai provider")
            || value.startsWith("remote ai endpoints are blocked")
            || value.startsWith("the configured openai-compatible endpoint")
            || value.startsWith("llama.cpp did not start");
    }

    private static void setCompanionAnimation(ServerPlayer player, int state) {
        if (player == null || player.level().isClientSide()) return;
        ServerLevel level = (ServerLevel) player.level();
        level.getEntitiesOfClass(ChatGptEntity.class,
            player.getBoundingBox().inflate(16.0),
            entity -> entity.getType() == ChatGptEntityTypes.CHATGPT && entity.isAlive())
            .forEach(entity -> {
                if (state == 1) entity.showThinkingAnimation();
                else if (state == 2) entity.showExecutingAnimation();
                else entity.clearActionAnimation();
            });
    }

    private static boolean tryBuildRequestedHouse(MinecraftServer server, PendingQuestion pending) {
        MinecraftBuildIntent.Request request = MinecraftBuildIntent.parse(pending.text());
        if (request == null) return false;

        ServerPlayer player = server.getPlayerList().getPlayer(pending.playerId());
        if (player == null || !isCurrentSession(pending)) return true;
        ServerLevel level = (ServerLevel) player.level();
        Direction facing = player.getDirection();
        Direction front = facing.getOpposite();
        Direction widthAxis = facing.getCounterClockWise();
        BlockPos center = player.blockPosition().relative(facing, request.distanceBlocks());
        int baseY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, center.getX(), center.getZ());
        int minX = center.getX() - 3, maxX = center.getX() + 3;
        int minZ = center.getZ() - 3, maxZ = center.getZ() + 3;

        // Keep the entire cottage and roof clear; never overwrite an existing build.
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int y = baseY; y <= baseY + 8; y++) {
                    BlockPos check = new BlockPos(x, y, z);
                    if (!level.hasChunkAt(check)) {
                        finishAssistantReply(server, pending,
                            "I couldn't build the cottage because the target area is not loaded. Move closer and ask again.");
                        return true;
                    }
                    var state = level.getBlockState(check);
                    if (!state.isAir() && !state.canBeReplaced()) {
                        finishAssistantReply(server, pending,
                            "I left the area untouched because the 7×7 cottage footprint is obstructed. Choose a clear spot and ask again.");
                        return true;
                    }
                }
            }
        }

        BlockPos door = center.relative(front, 3);
        String doorFacing = front.getName();
        JsonArray commands = new JsonArray();
        commands.add("fill " + minX + " " + baseY + " " + minZ + " " + maxX + " " + baseY + " " + maxZ + " minecraft:stone_bricks");
        commands.add("fill " + minX + " " + (baseY + 1) + " " + minZ + " " + maxX + " " + (baseY + 4) + " " + maxZ + " minecraft:spruce_planks hollow");
        commands.add("fill " + (minX + 1) + " " + (baseY + 1) + " " + (minZ + 1) + " "
            + (maxX - 1) + " " + (baseY + 1) + " " + (maxZ - 1) + " minecraft:stripped_spruce_wood");

        // Structural timber corner posts.
        for (int[] corner : new int[][]{{minX,minZ},{minX,maxZ},{maxX,minZ},{maxX,maxZ}}) {
            commands.add("fill " + corner[0] + " " + (baseY + 1) + " " + corner[1]
                + " " + corner[0] + " " + (baseY + 4) + " " + corner[1] + " minecraft:stripped_spruce_log");
        }

        // Six stair courses and a ridge create a pitched roof rather than a flat lid.
        for (int step = 0; step <= 2; step++) {
            int roofY = baseY + 5 + step;
            int lowZ = minZ + step, highZ = maxZ - step;
            commands.add("fill " + minX + " " + roofY + " " + lowZ + " " + maxX + " " + roofY + " " + lowZ
                + " minecraft:dark_oak_stairs[facing=south,half=bottom,shape=straight]");
            commands.add("fill " + minX + " " + roofY + " " + highZ + " " + maxX + " " + roofY + " " + highZ
                + " minecraft:dark_oak_stairs[facing=north,half=bottom,shape=straight]");
        }
        commands.add("fill " + minX + " " + (baseY + 8) + " " + center.getZ()
            + " " + maxX + " " + (baseY + 8) + " " + center.getZ() + " minecraft:dark_oak_slab[type=top]");

        // Centered door, two front windows and two side windows.
        BlockPos frontWindowLeft = door.relative(widthAxis, -2);
        BlockPos frontWindowRight = door.relative(widthAxis, 2);
        commands.add("fill " + door.getX() + " " + (baseY + 1) + " " + door.getZ()
            + " " + door.getX() + " " + (baseY + 2) + " " + door.getZ() + " minecraft:air");
        commands.add("setblock " + door.getX() + " " + (baseY + 1) + " " + door.getZ()
            + " minecraft:spruce_door[facing=" + doorFacing + ",half=lower]");
        commands.add("setblock " + door.getX() + " " + (baseY + 2) + " " + door.getZ()
            + " minecraft:spruce_door[facing=" + doorFacing + ",half=upper]");
        for (BlockPos window : new BlockPos[]{frontWindowLeft, frontWindowRight}) {
            commands.add("fill " + window.getX() + " " + (baseY + 2) + " " + window.getZ()
                + " " + window.getX() + " " + (baseY + 3) + " " + window.getZ() + " minecraft:glass");
        }
        for (Direction side : new Direction[]{widthAxis, widthAxis.getOpposite()}) {
            BlockPos window = center.relative(side, 3);
            commands.add("fill " + window.getX() + " " + (baseY + 2) + " " + window.getZ()
                + " " + window.getX() + " " + (baseY + 3) + " " + window.getZ() + " minecraft:glass");
        }

        // Porch, support posts, lantern, chest, crafting table and furnace.
        BlockPos porchCenter = door.relative(front, 1);
        BlockPos porchLeft = porchCenter.relative(widthAxis, -2);
        BlockPos porchRight = porchCenter.relative(widthAxis, 2);
        commands.add("fill " + porchLeft.getX() + " " + baseY + " " + porchLeft.getZ()
            + " " + porchRight.getX() + " " + baseY + " " + porchRight.getZ() + " minecraft:spruce_slab[type=bottom]");
        for (int side : new int[]{-2, 2}) {
            BlockPos post = porchCenter.relative(widthAxis, side);
            commands.add("fill " + post.getX() + " " + (baseY + 1) + " " + post.getZ()
                + " " + post.getX() + " " + (baseY + 3) + " " + post.getZ() + " minecraft:spruce_log");
        }
        commands.add("setblock " + center.getX() + " " + (baseY + 3) + " " + center.getZ() + " minecraft:lantern[hanging=true]");
        commands.add("setblock " + (center.getX() - 1) + " " + (baseY + 2) + " " + (center.getZ() - 1) + " minecraft:crafting_table");
        commands.add("setblock " + (center.getX() + 1) + " " + (baseY + 2) + " " + (center.getZ() - 1) + " minecraft:chest");
        commands.add("setblock " + (center.getX() + 1) + " " + (baseY + 2) + " " + (center.getZ() + 1)
            + " minecraft:furnace[facing=" + doorFacing + "]");

        JsonObject toolCall = new JsonObject();
        toolCall.addProperty("tool", "minecraft_build");
        toolCall.add("commands", commands);
        store.append("assistant", toolCall.toString(), pending.playerId(), pending.playerName(),
            pending.dimension(), "tool_call", "minecraft_build");
        String result = AiToolExecutor.execute(server, player, pending.playerId(), pending.playerName(),
            toolCall, memory, FabricLoader.getInstance().getGameDir(), server.getWorldPath(LevelResource.ROOT));
        store.append("tool", result, pending.playerId(), pending.playerName(),
            pending.dimension(), "tool_result", "minecraft_build");

        String expected = "Summary: " + commands.size() + "/" + commands.size()
            + " commands reported a positive result.";
        if (result.contains(expected)) {
            finishAssistantReply(server, pending, "Done! I built a detailed spruce cottage about "
                + request.distanceBlocks() + " blocks ahead, with a stone foundation, timber corners, pitched roof, porch, windows, lantern, chest, crafting table and furnace.");
        } else {
            finishAssistantReply(server, pending, "I tried to build the cottage, but Minecraft did not confirm every placement. "
                + "Check the command feedback above and make sure you have building permissions. " + result);
        }
        return true;
    }

private static String extractExplicitMemoryNote(String text) {
        String value = text == null ? "" : text.trim();
        String lower = value.toLowerCase(Locale.ROOT);
        String[] prefixes = {
            "please remember that ", "please remember ", "remember that ",
            "remember ", "don't forget that ", "dont forget that ",
            "save this for later: "
        };
        for (String prefix : prefixes) {
            if (lower.startsWith(prefix)) {
                String note = value.substring(prefix.length()).trim();
                return note.isEmpty() ? null : note;
            }
        }
        return null;
    }

    private static boolean containsSecretRequest(String note) {
        String lower = note.toLowerCase(Locale.ROOT);
        return lower.contains("password") || lower.contains("passcode")
            || lower.contains("api key") || lower.contains("access token")
            || lower.contains("private key") || lower.contains("one-time code")
            || lower.contains("recovery code");
    }

    private static boolean asksForMemoryList(String text) {
        String lower = text == null ? "" : text.toLowerCase(Locale.ROOT).trim();
        return lower.equals("what do you remember?")
            || lower.equals("what do you remember about me?")
            || lower.equals("what have you remembered?")
            || lower.equals("show my memories")
            || lower.equals("list my memories")
            || lower.equals("what is in your memory?");
    }

    private static void requestAssistantReply(MinecraftServer server, PendingQuestion pending, int toolRound) {
        requestAssistantReply(server, pending, toolRound, "");
    }

    private static void requestAssistantReply(MinecraftServer server, PendingQuestion pending,
                                              int toolRound, String actionPlan) {
        ServerPlayer activePlayer = server.getPlayerList().getPlayer(pending.playerId());
        if (activePlayer != null) setCompanionAnimation(activePlayer, 1);
        JsonArray history = store.snapshot(pending.playerId());
        String systemPrompt = PromptFiles.loadCombined(dataRoot.resolve("prompts"));
        if (actionPlan != null && !actionPlan.isBlank()) {
            systemPrompt += "\n\nPRIVATE EXECUTION CONTEXT — concise plan summary from the separate planner chat. "
                + "Use it to carry out the request, but do not quote or reveal it to the player:\n" + actionPlan;
        }
        String memoryPrompt = memory.promptContext(pending.playerId());

        OllamaClient.ask(systemPrompt, memoryPrompt, history).whenComplete((answer, error) ->
            server.execute(() -> {
                if (!isCurrentSession(pending)) return;
                ServerPlayer player = server.getPlayerList().getPlayer(pending.playerId());
                String response = error == null ? answer : "ChatGPT request failed: " + rootMessage(error);
                var toolCall = AiToolExecutor.findToolCall(response);

                if (toolCall.isPresent()) {
                    if (toolRound >= MAX_TOOL_ROUNDS) {
                        finishAssistantReply(server, pending,
                            "I reached the maximum number of tool steps for this reply.");
                        return;
                    }
                    String toolName = toolCall.get().get("tool").getAsString();
                    JsonObject toolRequest = toolCall.get().deepCopy();
                    store.append("assistant", response, pending.playerId(), pending.playerName(),
                        pending.dimension(), "tool_call", toolName);
                    if (player != null) setCompanionAnimation(player, 2);
                    java.nio.file.Path gameDirectory = FabricLoader.getInstance().getGameDir();
                    java.nio.file.Path activeWorld = server.getWorldPath(LevelResource.ROOT);
                    if (AiToolExecutor.isAsyncTool(toolRequest)) {
                        CompletableFuture.supplyAsync(() -> AiToolExecutor.execute(server, player,
                            pending.playerId(), pending.playerName(), toolRequest, memory, gameDirectory, activeWorld))
                            .whenComplete((toolResult, toolError) -> server.execute(() -> {
                                if (!isCurrentSession(pending)) return;
                                String result = toolError == null ? toolResult : "Tool error: " + rootMessage(toolError);
                                store.append("tool", result, pending.playerId(), pending.playerName(),
                                    pending.dimension(), "tool_result", toolName);
                                if (result.startsWith("RESTART_REQUIRED:")) {
                                    ServerPlayer requester = server.getPlayerList().getPlayer(pending.playerId());
                                    if (requester != null) requestRestartConfirmation(requester);
                                    result = "Installation completed. A restart confirmation was displayed to the player.";
                                }
                                requestAssistantReply(server, pending, toolRound + 1, actionPlan);
                            }));
                    } else {
                        String toolResult = AiToolExecutor.execute(server, player, pending.playerId(),
                            pending.playerName(), toolRequest, memory, gameDirectory, activeWorld);
                        store.append("tool", toolResult, pending.playerId(), pending.playerName(),
                            pending.dimension(), "tool_result", toolName);
                        requestAssistantReply(server, pending, toolRound + 1, actionPlan);
                    }
                    return;
                }

                finishAssistantReply(server, pending, response);
            })
        );
    }

    private static void finishAssistantReply(MinecraftServer server, PendingQuestion pending, String response) {
        if (!isCurrentSession(pending)) return;
        String safeResponse = response == null || response.isBlank()
            ? "(ChatGPT returned an empty response.)" : response.trim();
        ServerPlayer companionOwner = server.getPlayerList().getPlayer(pending.playerId());
        if (companionOwner != null) setCompanionAnimation(companionOwner, 0);
        store.append("assistant", safeResponse, pending.playerId(), pending.playerName(),
            pending.dimension(), "assistant_reply", null);

        ServerPlayer player = server.getPlayerList().getPlayer(pending.playerId());
        if (player != null) incomingTyping.add(new TypewriterTask(player.getUUID(), safeResponse));

        activePlayers.remove(pending.playerId());
        startNextQuestion(server, pending.playerId());
    }

    private static void tickUiQueues(MinecraftServer server) {
        CompactionUpdate update = compactionUpdates.poll();
        if (update != null) {
            ServerPlayer player = server.getPlayerList().getPlayer(update.playerId());
            if (player != null) {
                if (update.completionMessage() != null) {
                    player.sendSystemMessage(Component.literal("[ChatGPT] " + update.completionMessage())
                        .withStyle(ChatFormatting.GREEN));
                } else {
                    player.sendSystemMessage(compactionProgressComponent(update.percent(),
                        update.totalMb(), update.mbPerPercent()));
                }
            }
        }

        TypewriterTask task = typing.peekFirst();
        if (task == null) {
            task = incomingTyping.poll();
            if (task != null) typing.addLast(task);
        }
        if (task == null) return;

        ServerPlayer player = server.getPlayerList().getPlayer(task.playerId);
        if (player == null) {
            typing.removeFirst();
            return;
        }

        if (++task.tickDelay < 2) return;
        task.tickDelay = 0;
        if (task.index < task.codePoints.length) {
            task.visible.appendCodePoint(task.codePoints[task.index++]);
            sendActionBar(player, Component.literal("[ChatGPT] ").withStyle(ChatFormatting.GREEN)
                .append(Component.literal(task.visible.toString()).withStyle(ChatFormatting.WHITE)));
        } else {
            sendActionBar(player, Component.empty());
            player.sendSystemMessage(Component.literal("[ChatGPT] ").withStyle(ChatFormatting.GREEN)
                .append(Component.literal(task.visible.toString()).withStyle(ChatFormatting.WHITE)));
            typing.removeFirst();
        }
    }

    private static Component compactionProgressComponent(int percent, double totalMb, double mbPerPercent) {
        int filled = Math.max(0, Math.min(20, percent / 5));
        String bar = "█".repeat(filled) + "░".repeat(20 - filled);
        String scale = String.format(Locale.ROOT, " 1%% ≈ %.3f MB (total %.3f MB)", mbPerPercent, totalMb);

        return Component.literal("[ChatGPT]").withStyle(ChatFormatting.GREEN)
            .append(Component.literal(" Used ID: Compact ").withStyle(ChatFormatting.WHITE))
            .append(Component.literal("[Progress]: ").withStyle(ChatFormatting.GOLD))
            .append(Component.literal(percent + "% ").withStyle(ChatFormatting.YELLOW))
            .append(Component.literal(bar + scale).withStyle(ChatFormatting.YELLOW));
    }

    private static void sendActionBar(ServerPlayer player, Component text) {
        player.connection.send(new ClientboundSetActionBarTextPacket(text));
    }

    public static void requestRestartConfirmation(ServerPlayer player) {
        if (player == null) return;
        if (!restartConfirmationPending.compareAndSet(false, true)) {
            player.sendSystemMessage(Component.literal("A restart confirmation is already pending."));
            return;
        }
        restartRequester = player.getUUID();
        restartAccepted = null;
        player.sendSystemMessage(Component.literal("ChatGPT wants to restart your game for mods.")
            .withStyle(ChatFormatting.GOLD));
        player.sendSystemMessage(Component.literal("Accept? ")
            .withStyle(ChatFormatting.WHITE)
            .append(Component.literal("[Y] Accept").withStyle(ChatFormatting.GREEN))
            .append(Component.literal("  "))
            .append(Component.literal("[N] Decline").withStyle(ChatFormatting.RED)));
        player.sendSystemMessage(Component.literal("Use /gptid Y or /gptid N."));
    }

    public static Boolean getRestartDecision() { return restartAccepted; }

    private static boolean isCurrentSession(PendingQuestion pending) {
        AtomicLong epoch = SESSION_EPOCHS.get(pending.playerId());
        return epoch == null || epoch.get() == pending.sessionEpoch();
    }

    /** Invalidate unfinished work before archiving so late Ollama/tool callbacks cannot recreate an old session. */
    public static void archiveSessionFor(UUID playerId) {
        if (playerId == null) return;
        SESSION_EPOCHS.computeIfAbsent(playerId, ignored -> new AtomicLong()).incrementAndGet();
        ConcurrentLinkedQueue<PendingQuestion> queued = pendingQuestions.remove(playerId);
        if (queued != null) queued.clear();
        activePlayers.remove(playerId);
        incomingTyping.removeIf(task -> task.playerId.equals(playerId));
        typing.removeIf(task -> task.playerId.equals(playerId));
        if (store != null) store.archiveAndClearPlayer(playerId);
        if (plannerStore != null) plannerStore.archiveAndClearPlayer(playerId);
    }

    public static void cancelRestartFor(UUID playerId) {
        if (playerId != null && playerId.equals(restartRequester)) {
            restartRequester = null;
            restartAccepted = Boolean.FALSE;
            restartConfirmationPending.set(false);
        }
    }

    private static String rootMessage(Throwable error) {
        Throwable cause = error;
        while (cause.getCause() != null) cause = cause.getCause();
        return cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
    }

    private static String runEntitySmoke(MinecraftServer server) {
        ServerLevel dimension = server.getLevel(GptPortalService.GPT_DIMENSION);
        if (dimension == null) return "The custom dimension gpt:gpt was not loaded.";

        ChatGptEntity entity = ChatGptEntityTypes.CHATGPT.create(dimension, EntitySpawnReason.COMMAND);
        if (entity == null) return "ChatGPT entity factory returned null.";
        entity.setPos(0.5, 70.0, 0.5);
        if (!dimension.addFreshEntity(entity)) return "ChatGPT entity could not be added to the dimension.";
        entity.discard();

        ChatGptEntity nothing = ChatGptEntityTypes.NONE.create(dimension, EntitySpawnReason.COMMAND);
        if (nothing == null) return "Nothingness entity factory returned null.";
        nothing.setPos(1.5, 70.0, 0.5);
        if (!dimension.addFreshEntity(nothing) || !nothing.isInvisible()) {
            nothing.discard();
            return "Nothingness entity did not spawn invisibly.";
        }
        nothing.discard();
        return null;
    }

    private static void sendHelp(net.minecraft.commands.CommandSourceStack source) {
        source.sendSuccess(() -> Component.literal(
            "/gptid help | status | test | ollama [check|setup] | spawn [portal|chatgpt|gpt|ai|me|steve|agent|artificial intelligence|none] | dimension | ask <message> | history | memory | compact | Y | N"), false);
        source.sendSuccess(() -> Component.literal(
            "Summon with /summon gptid:chatgpt or /summon gptid:none. Get the portal interior with /give @s gptid:stone."), false);
        source.sendSuccess(() -> Component.literal(
            "Use /gptid-config to choose an AI provider and open the tabbed settings screen."), false);
        source.sendSuccess(() -> Component.literal(
            "Separate planner transcript: gptid/chats/planning.json; player-facing transcript: gptid/chats/chat.json"), false);
        source.sendSuccess(() -> Component.literal(
            "Plain chat is sent to ChatGPT when you are within 16 blocks of its entity."), false);
        source.sendSuccess(() -> Component.literal(
            "Transcript: gptid/chats/chat.json; persistent memory: gptid/chats/memory.json"), false);
    }
}
