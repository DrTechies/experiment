package dev.gptid.client;

import dev.gptid.ChatGptEntityTypes;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import dev.gptid.GptDimension;

public final class GptDimensionClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityRenderers.register(ChatGptEntityTypes.CHATGPT, ChatGptEntityRenderer::new);
        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
            if (GptDimension.RESTART_MARKER.equals(message.getString())) {
                Minecraft.getInstance().execute(Minecraft.getInstance()::stop);
                return false;
            }
            return true;
        });
    }
}
