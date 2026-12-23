package dev.gptid.client;

import com.geckolib.renderer.GeoEntityRenderer;
import dev.gptid.ChatGptEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public final class ChatGptEntityRenderer extends GeoEntityRenderer<ChatGptEntity, LivingEntityRenderState> {
    public ChatGptEntityRenderer(EntityRendererProvider.Context context) {
        super(context, new ChatGptGeoModel());
        withScale(1.0F, 1.0F);
    }
}
