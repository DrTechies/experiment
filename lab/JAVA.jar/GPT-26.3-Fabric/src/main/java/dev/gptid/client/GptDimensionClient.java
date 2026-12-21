package dev.gptid.client;

import dev.gptid.ChatGptEntityTypes;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.renderer.entity.EntityRenderers;

public final class GptDimensionClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityRenderers.register(ChatGptEntityTypes.CHATGPT, ChatGptEntityRenderer::new);
    }
}
