package dev.gptid.client;

import com.geckolib.model.GeoModel;
import com.geckolib.renderer.base.GeoRenderState;
import dev.gptid.ChatGptEntity;
import net.minecraft.resources.Identifier;

/** Player-proportioned rig using the existing 64x64 skin and exact 8x8 face UV. */
public final class ChatGptGeoModel extends GeoModel<ChatGptEntity> {
    private static final Identifier MODEL = Identifier.fromNamespaceAndPath("gptid", "chatgpt");
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("gptid", "textures/entity/chatgpt_skin.png");
    private static final Identifier ANIMATIONS = Identifier.fromNamespaceAndPath("gptid", "chatgpt");

    @Override
    public Identifier getModelResource(GeoRenderState state) {
        return MODEL;
    }

    @Override
    public Identifier getTextureResource(GeoRenderState state) {
        return TEXTURE;
    }

    @Override
    public Identifier getAnimationResource(ChatGptEntity entity) {
        return ANIMATIONS;
    }
}
