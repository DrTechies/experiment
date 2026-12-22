package dev.gptid;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.Vec3;

import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;

public final class GptDimension implements ModInitializer {
    public static final String MOD_ID = "gptid";
    private static ChatStore store;
    private static Path dataRoot;
    private static final AtomicBoolean restartConfirmationPending = new AtomicBoolean(false);
    private static volatile Boolean restartAccepted = null;

    @Override
    public void onInitialize() {
        dataRoot = FabricLoader.getInstance().getGameDir().resolve("gptid");
        store = new ChatStore(dataRoot.resolve("chats").resolve("chat.json"));
        PromptFiles.ensure(dataRoot.resolve("prompts"));
        ChatGptEntityTypes.register();

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
            dispatcher.register(Commands.literal("gptid")
                .executes(ctx -> {
                    sendHelp(ctx.getSource());
                    return 1;
                })
                .then(Commands.literal("help").executes(ctx -> {
                    sendHelp(ctx.getSource());
                    return 1;
                }))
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
                            store.append("user", question);
                            ctx.getSource().sendSuccess(() -> Component.literal("[You] " + question), false);
                            OllamaClient.ask(question).thenAccept(answer ->
                                ctx.getSource().getServer().execute(() -> {
                                    store.append("assistant", answer);
                                    ctx.getSource().sendSuccess(() -> Component.literal("[ChatGPT] " + answer), false);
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

    /** Called by the future client-side installer/restart flow before showing its Y/N prompt. */
    public static void requestRestartConfirmation() {
        restartAccepted = null;
        restartConfirmationPending.set(true);
    }

    /** Returns null while awaiting a decision, otherwise the last accepted/declined decision. */
    public static Boolean getRestartDecision() {
        return restartAccepted;
    }

    private static void sendHelp(net.minecraft.commands.CommandSourceStack source) {
        source.sendSuccess(() -> Component.literal(
            "/gptid help | status | spawn | ask <message> | compact | Y | N"), false);
    }
}
