package dev.gptid.client;

import dev.gptid.ChatGptEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Vanilla wide Steve geometry with GPT Dimension's dedicated monochrome skin.
 *
 * Important: do not use AvatarRenderState here. Minecraft 26.3 treats that state
 * specially and routes it to the vanilla player renderer, bypassing this entity's
 * registered renderer and custom getTextureLocation implementation.
 */
public final class ChatGptEntityRenderer
    extends HumanoidMobRenderer<ChatGptEntity, HumanoidRenderState, HumanoidModel<HumanoidRenderState>> {

    private static final Logger LOGGER = LoggerFactory.getLogger("GPT Dimension");
    private static final AtomicBoolean TEXTURE_DIAGNOSTIC_WRITTEN = new AtomicBoolean();
    private static final Identifier SKIN =
        Identifier.fromNamespaceAndPath("gptid", "textures/entity/chatgpt_skin.png");

    public static Identifier textureIdentifier() {
        return SKIN;
    }

    public ChatGptEntityRenderer(EntityRendererProvider.Context context) {
        // Reuse the wide player mesh and its 64x64 UV layout, but a normal humanoid
        // render state so EntityRenderDispatcher selects this renderer by entity type.
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.35F);
        LOGGER.info("[GPTID] ChatGPT renderer constructed with dedicated texture {}", SKIN);
    }

    @Override
    public HumanoidRenderState createRenderState() {
        return new HumanoidRenderState();
    }

    @Override
    public void extractRenderState(ChatGptEntity entity, HumanoidRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
    }

    @Override
    public Identifier getTextureLocation(HumanoidRenderState state) {
        if (TEXTURE_DIAGNOSTIC_WRITTEN.compareAndSet(false, true)) {
            boolean present = Minecraft.getInstance().getResourceManager().getResource(SKIN).isPresent();
            if (present) {
                LOGGER.info("[GPTID] ChatGPT texture is present in the active resource manager: {}", SKIN);
            } else {
                LOGGER.error("[GPTID] ChatGPT texture is MISSING from the active resource manager: {}", SKIN);
            }
        }
        return SKIN;
    }
}
