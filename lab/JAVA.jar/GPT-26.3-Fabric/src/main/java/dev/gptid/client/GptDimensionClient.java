package dev.gptid.client;

import dev.gptid.ChatGptEntityTypes;
import dev.gptid.GptDimension;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class GptDimensionClient implements ClientModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("GPT Dimension");

    @Override
    public void onInitializeClient() {
        EntityRenderers.register(ChatGptEntityTypes.CHATGPT, ChatGptEntityRenderer::new);
        EntityRenderers.register(ChatGptEntityTypes.NONE, ChatGptEntityRenderer::new);
        LOGGER.info("[GPTID] Registered gptid:chatgpt client renderer; texture={}",
            ChatGptEntityRenderer.textureIdentifier());

        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
            if (GptDimension.RESTART_MARKER.equals(message.getString())) {
                Minecraft.getInstance().execute(Minecraft.getInstance()::stop);
                return false;
            }
            return true;
        });
    }
}
