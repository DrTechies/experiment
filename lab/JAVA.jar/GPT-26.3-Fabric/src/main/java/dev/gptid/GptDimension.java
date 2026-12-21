package dev.gptid;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.EntitySpawnReason;

import java.nio.file.Path;

public final class GptDimension implements ModInitializer {
    public static final String MOD_ID = "gptid";
    private static ChatStore store;

    @Override
    public void onInitialize() {
        Path root = FabricLoader.getInstance().getGameDir().resolve("gptid");
        store = new ChatStore(root.resolve("chats").resolve("chat.json"));
        PromptFiles.ensure(root.resolve("prompts"));
        ChatGptEntityTypes.register();

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
            dispatcher.register(Commands.literal("gptid")
                .then(Commands.literal("spawn").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    ServerLevel level = (ServerLevel) player.level();
                    Vec3 spawn = player.position().add(player.getLookAngle().scale(2.0));
                    ChatGptEntity entity = ChatGptEntityTypes.CHATGPT.create(level, EntitySpawnReason.COMMAND);
                    if (entity == null) return 0;
                    entity.setPos(spawn.x, spawn.y, spawn.z);
                    level.addFreshEntity(entity);
                    ctx.getSource().sendSuccess(() -> Component.literal("Spawned ChatGPT."), false);
                    return 1;
                }))
                .then(Commands.literal("compact").executes(ctx -> {
                    try {
                        store.compact();
                        ctx.getSource().sendSuccess(() -> Component.literal("[ChatGPT] Used ID: Compact"), false);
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
                            ctx.getSource().sendSuccess(() -> Component.literal("[You] " + question), false);
                            OllamaClient.ask(question).thenAccept(answer ->
                                ctx.getSource().getServer().execute(() ->
                                    ctx.getSource().sendSuccess(() -> Component.literal("[ChatGPT] " + answer), false)));
                            return 1;
                        })))
            )
        );
    }
}
