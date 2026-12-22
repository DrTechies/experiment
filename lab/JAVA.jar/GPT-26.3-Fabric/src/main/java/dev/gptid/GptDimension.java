package dev.gptid;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.Vec3;

import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;

public final class GptDimension implements ModInitializer {
    public static final String MOD_ID = "gptid";
    private static final int MAX_TOOL_ROUNDS = 5;
    private static final int CHATGPT_RANGE_BLOCKS = 16;

    private static ChatStore store;
    private static Path dataRoot;

    private static final AtomicBoolean restartConfirmationPending = new AtomicBoolean(false);
    private static volatile Boolean restartAccepted = null;

    private static final ConcurrentLinkedQueue<TypewriterTask> incomingTyping = new ConcurrentLinkedQueue<>();
    private static final ArrayDeque<TypewriterTask> typing = new ArrayDeque<>();
    private static final ConcurrentLinkedQueue<CompactionUpdate> compactionUpdates = new ConcurrentLinkedQueue<>();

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
        store = new ChatStore(dataRoot.resolve("chats").resolve("chat.json"));
        try {
            PromptFiles.ensure(dataRoot.resolve("prompts"));
        } catch (Exception exception) {
            throw new IllegalStateException("Could not create GPT Dimension prompt files.", exception);
        }
        ChatGptEntityTypes.register();

        ServerTickEvents.END_SERVER_TICK.register(GptDimension::tickUiQueues);

        ServerMessageEvents.ALLOW_CHAT_MESSAGE.register((message, sender, boundChatType) -> {
            if (!isNearChatGpt(sender)) return true;
            String question = message.decoratedContent().getString().trim();
            if (question.isEmpty()) return false;
            submitPrompt(((ServerLevel) sender.level()).getServer(), sender, question);
            return false;
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
            dispatcher.register(Commands.literal("gptid")
                .executes(ctx -> { sendHelp(ctx.getSource()); return 1; })
                .then(Commands.literal("help").executes(ctx -> { sendHelp(ctx.getSource()); return 1; }))
                .then(Commands.literal("status").executes(ctx -> {
                    ctx.getSource().sendSuccess(() -> Component.literal(
                        "GPT Dimension: entity gptid:chatgpt; Ollama http://127.0.0.1:11434; model qwen2.5:0.5b; memory "
                            + dataRoot.resolve("chats").resolve("chat.json")
                            + "; prompts " + dataRoot.resolve("prompts")), false);
                    return 1;
                }))
                .then(Commands.literal("spawn").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    ServerLevel level = (ServerLevel) player.level();
                    Vec3 spawn = player.position().add(player.getLookAngle().scale(2.0));
                    ChatGptEntity entity = ChatGptEntityTypes.CHATGPT.create(level, EntitySpawnReason.COMMAND);
                    if (entity == null) {
                        ctx.getSource().sendFailure(Component.literal("Could not create the ChatGPT entity."));
                        return 0;
                    }
                    entity.setPos(spawn.x, spawn.y, spawn.z);
                    if (!level.addFreshEntity(entity)) {
                        ctx.getSource().sendFailure(Component.literal("Could not add the ChatGPT entity to this world."));
                        return 0;
                    }
                    ctx.getSource().sendSuccess(() -> Component.literal("Spawned ChatGPT."), false);
                    return 1;
                }))
                .then(Commands.literal("compact").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    UUID playerId = player.getUUID();
                    MinecraftServer server = ctx.getSource().getServer();

                    player.sendSystemMessage(Component.literal("[ChatGPT] Used ID: Compact")
                        .withStyle(ChatFormatting.GREEN));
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
                                StringArgumentType.getString(ctx, "message"));
                            return 1;
                        })))
                .then(Commands.literal("Y").executes(ctx -> {
                    if (!restartConfirmationPending.compareAndSet(true, false)) {
                        ctx.getSource().sendFailure(Component.literal("There is no pending game-restart request."));
                        return 0;
                    }
                    restartAccepted = Boolean.TRUE;
                    ctx.getSource().sendSuccess(() -> Component.literal("Restart request accepted."), false);
                    return 1;
                }))
                .then(Commands.literal("N").executes(ctx -> {
                    if (!restartConfirmationPending.compareAndSet(true, false)) {
                        ctx.getSource().sendFailure(Component.literal("There is no pending game-restart request."));
                        return 0;
                    }
                    restartAccepted = Boolean.FALSE;
                    ctx.getSource().sendSuccess(() -> Component.literal("Restart request declined."), false);
                    return 1;
                }))
            )
        );
    }

    private static boolean isNearChatGpt(ServerPlayer player) {
        ServerLevel level = (ServerLevel) player.level();
        return !level.getEntitiesOfClass(ChatGptEntity.class,
            player.getBoundingBox().inflate(CHATGPT_RANGE_BLOCKS)).isEmpty();
    }

    private static void submitPrompt(MinecraftServer server, ServerPlayer player, String question) {
        if (question == null || question.isBlank()) return;
        String cleanQuestion = question.trim();
        if (cleanQuestion.length() > 8000) {
            player.sendSystemMessage(Component.literal("[ChatGPT] Message is too long (maximum 8000 characters)."));
            return;
        }
        store.append("user", cleanQuestion);
        player.sendSystemMessage(Component.literal("[You] " + cleanQuestion));
        sendActionBar(player, Component.literal("[ChatGPT] Thinking...").withStyle(ChatFormatting.GREEN));
        requestAssistantReply(server, player.getUUID(), 0);
    }

    private static void requestAssistantReply(MinecraftServer server, UUID playerId, int toolRound) {
        JsonArray history = store.snapshot();
        String systemPrompt = PromptFiles.loadCombined(dataRoot.resolve("prompts"));

        OllamaClient.ask(systemPrompt, history).whenComplete((answer, error) ->
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayer(playerId);
                if (player == null) return;

                String response = error == null ? answer : "ChatGPT request failed: " + rootMessage(error);
                var toolCall = AiToolExecutor.findToolCall(response);
                if (toolCall.isPresent()) {
                    if (toolRound >= MAX_TOOL_ROUNDS) {
                        finishAssistantReply(player, "I reached the maximum number of tool steps for this reply.");
                        return;
                    }
                    String toolResult = AiToolExecutor.execute(server, player, toolCall.get());
                    store.append("tool", toolResult);
                    requestAssistantReply(server, playerId, toolRound + 1);
                    return;
                }

                finishAssistantReply(player, response);
            })
        );
    }

    private static void finishAssistantReply(ServerPlayer player, String response) {
        String safeResponse = response == null || response.isBlank() ? "(ChatGPT returned an empty response.)" : response.trim();
        store.append("assistant", safeResponse);
        incomingTyping.add(new TypewriterTask(player.getUUID(), "[ChatGPT] " + safeResponse));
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
            sendActionBar(player, Component.literal(task.visible.toString()));
        } else {
            sendActionBar(player, Component.empty());
            player.sendSystemMessage(Component.literal("[ChatGPT] " + task.visible));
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

    /** Called by the future installer/restart flow before it displays the Y/N prompt. */
    public static void requestRestartConfirmation() {
        restartAccepted = null;
        restartConfirmationPending.set(true);
    }

    public static Boolean getRestartDecision() {
        return restartAccepted;
    }

    private static String rootMessage(Throwable error) {
        Throwable cause = error;
        while (cause.getCause() != null) cause = cause.getCause();
        return cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
    }

    private static void sendHelp(net.minecraft.commands.CommandSourceStack source) {
        source.sendSuccess(() -> Component.literal(
            "/gptid help | status | spawn | ask <message> | compact | Y | N"), false);
        source.sendSuccess(() -> Component.literal(
            "Plain chat is sent to ChatGPT when you are within 16 blocks of its entity."), false);
    }
}
