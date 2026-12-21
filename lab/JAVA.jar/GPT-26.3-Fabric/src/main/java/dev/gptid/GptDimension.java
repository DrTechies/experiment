package dev.gptid;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.minecraft.server.command.CommandManager;
import net.minecraft.text.Text;
import java.nio.file.Path;

public final class GptDimension implements ModInitializer {
    public static final String MOD_ID = "gptid";
    private static ChatStore store;

    @Override public void onInitialize() {
        Path root = Path.of(".").toAbsolutePath().normalize().resolve("gptid");
        store = new ChatStore(root.resolve("chats").resolve("chat.json"));
        PromptFiles.ensure(root.resolve("prompts"));
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
            dispatcher.register(CommandManager.literal("gptid")
                .then(CommandManager.literal("compact").executes(ctx -> {
                    try {
                        store.compact();
                        ctx.getSource().sendFeedback(() -> Text.literal("[ChatGPT] Used ID: Compact"), false);
                        return 1;
                    } catch (Exception e) {
                        ctx.getSource().sendError(Text.literal("GPT memory compaction failed: " + e.getMessage()));
                        return 0;
                    }
                }))
                .then(CommandManager.literal("ask")
                    .then(CommandManager.argument("message", StringArgumentType.greedyString())
                        .executes(ctx -> {
                            String question = StringArgumentType.getString(ctx, "message");
                            ctx.getSource().sendFeedback(() -> Text.literal("[You] " + question), false);
                            OllamaClient.ask(question).thenAccept(answer ->
                                ctx.getSource().getServer().execute(() ->
                                    ctx.getSource().sendFeedback(() -> Text.literal("[ChatGPT] " + answer), false)));
                            return 1;
                        })))
            )
        );
        ServerMessageEvents.CHAT_MESSAGE.register((message, player, params) -> {
            String body = message.getContent().getString();
            if (!body.startsWith("/")) store.append("user", body);
        });
    }
}
