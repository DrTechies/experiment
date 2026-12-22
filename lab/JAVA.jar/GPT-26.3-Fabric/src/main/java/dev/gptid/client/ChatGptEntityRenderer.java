package dev.gptid.client;

import dev.gptid.ChatGptEntity;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;

/**
 * Vanilla Steve/wide player geometry, using GPT Dimension's custom skin texture.
 * The skin is a regular 64x64 Minecraft player skin; no custom geometry is drawn.
 */
public final class ChatGptEntityRenderer
    extends HumanoidMobRenderer<ChatGptEntity, AvatarRenderState, PlayerModel> {

    private static final Identifier SKIN =
        Identifier.fromNamespaceAndPath("gptid", "textures/entity/chatgpt_skin.png");

    public ChatGptEntityRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel(context.bakeLayer(ModelLayers.PLAYER), false), 0.35F);
    }

    @Override
    public AvatarRenderState createRenderState() {
        return new AvatarRenderState();
    }

    @Override
    public void extractRenderState(ChatGptEntity entity, AvatarRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);

        // Use the plain base Steve mesh; the custom skin supplies all visible details.
        state.isSpectator = false;
        state.showHat = false;
        state.showJacket = false;
        state.showLeftPants = false;
        state.showRightPants = false;
        state.showLeftSleeve = false;
        state.showRightSleeve = false;
        state.showCape = false;
    }

    @Override
    public Identifier getTextureLocation(AvatarRenderState state) {
        return SKIN;
    }
}
