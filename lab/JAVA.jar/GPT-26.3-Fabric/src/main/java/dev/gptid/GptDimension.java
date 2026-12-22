package dev.gptid;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.Vec3;

import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;

public final class GptDimension implements ModInitializer {
    public static final String MOD_ID = "gptid";
    private static ChatStore store;
    private static Path dataRoot;
    private static final AtomicBoolean restartConfirmationPending = new AtomicBoolean(false);
    private static volatile Boolean restartAccepted = null;
    private static final ConcurrentLinkedQueue<TypewriterTask> incomingTyping = new ConcurrentLinkedQueue<>();
    private static final ArrayDeque<TypewriterTask> typing = new ArrayDeque<>();

    private static final class TypewriterTask {
        final UUID playerId;
        final String text;
        int index;
        int tickDelay;
        TypewriterTask(UUID playerId, String text) {
            this.playerId = playerId;
            this.text = text;
        }
    }

    @Override
    public void onInitialize() {
        dataRoot = FabricLoader.getInstance().getGameDir().resolve("gptid");
        store = new ChatStore(dataRoot.resolve("chats").resolve("chat.json"));
        PromptFiles.ensure(dataRoot.resolve("prompts"));
        ChatGptEntityTypes.register();

        ServerTickEvents.END_SERVER_TICK.register(GptDimension::tickTypewriter);

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
            dispatcher.register(Commands.literal("gptid")
                .executes(ctx -> { sendHelp(ctx.getSource()); return 1; })
                .then(Commands.literal("help").executes(ctx -> { sendHelp(ctx.getSource()); return 1; }))
                .then(Commands.literal("status").executes(ctx -> {
                    ctx.getSource().sendSuccess(() -> Component.literal(
                        "GPT Dimension: entity registered; Ollama endpoint http://127.0.0.1:11434; model qwen2.5:0.5b; memory " +
                        dataRoot.resolve("chats").resolve("chat.json")), false);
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
                    try {
                        store.compact();
                        ctx.getSource().sendSuccess(() -> Component.literal(
                            "[ChatGPT] Used ID: Compact — saved compacted memory to gptid/chats/chat.zip.json"), false);
                        return 1;
                    } catch (Exception e) {
                        ctx.getSource().sendFailure(Component.literal("GPT memory compaction failed: " + e.getMessage()));
                        return 0;
                    }
                }))
                .then(Commands.literal("ask")
                    .then(Commands.argument("message", StringArgumentType.greedyString())
                        .executes(ctx -> {
                            String question = StringArgumentType.getString(ctx, "message");
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            store.append("user", question);
                            ctx.getSource().sendSuccess(() -> Component.literal("[You] " + question), false);
                            UUID playerId = player.getUUID();
                            ctx.getSource().getServer().execute(() -> player.displayClientMessage(
                                Component.literal("[ChatGPT] Thinking..."), true));
                            OllamaClient.ask(question).thenAccept(answer ->
                                ctx.getSource().getServer().execute(() -> {
                                    store.append("assistant", answer);
                                    incomingTyping.add(new TypewriterTask(playerId, "[ChatGPT] " + answer));
                                }));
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

    private static void tickTypewriter(MinecraftServer server) {
        TypewriterTask task = typing.peekFirst();
        if (task == null) {
            task = incomingTyping.poll();
            if (task == null) return;
            typing.addLast(task);
        }
        ServerPlayer player = server.getPlayerList().getPlayer(task.playerId);
        if (player == null) {
            typing.removeFirst();
            return;
        }
        if (++task.tickDelay < 2) return;
        task.tickDelay = 0;
        if (task.index < task.text.length()) {
            task.index++;
            player.displayClientMessage(Component.literal(task.text.substring(0, task.index)), true);
        } else {
            player.displayClientMessage(Component.empty(), true);
            player.sendSystemMessage(Component.literal(task.text));
            typing.removeFirst();
        }
    }

    /** Called by the future client-side installer/restart flow before showing its Y/N prompt. */
    public static void requestRestartConfirmation() {
        restartAccepted = null;
        restartConfirmationPending.set(true);
    }

    public static Boolean getRestartDecision() { return restartAccepted; }

    private static void sendHelp(net.minecraft.commands.CommandSourceStack source) {
        source.sendSuccess(() -> Component.literal(
            "/gptid help | status | spawn | ask <message> | compact | Y | N"), false);
    }
}
