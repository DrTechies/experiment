package dev.gptid.client;

import dev.gptid.ChatGptEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Vanilla wide Steve geometry with GPT Dimension's own monochrome skin.
 * The renderer never reads the player's profile or Minecraft's default Steve skin.
 */
public final class ChatGptEntityRenderer
    extends HumanoidMobRenderer<ChatGptEntity, AvatarRenderState, PlayerModel> {

    private static final Logger LOGGER = LoggerFactory.getLogger("GPT Dimension");
    private static final AtomicBoolean TEXTURE_DIAGNOSTIC_WRITTEN = new AtomicBoolean();
    private static final Identifier SKIN =
        Identifier.fromNamespaceAndPath("gptid", "textures/entity/chatgpt_skin.png");

    public static Identifier textureIdentifier() {
        return SKIN;
    }

    public ChatGptEntityRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel(context.bakeLayer(ModelLayers.PLAYER), false), 0.35F);
        LOGGER.info("[GPTID] ChatGPT renderer constructed with dedicated texture {}", SKIN);
    }

    @Override
    public AvatarRenderState createRenderState() {
        return new AvatarRenderState();
    }

    @Override
    public void extractRenderState(ChatGptEntity entity, AvatarRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);

        // Keep the vanilla wide body, but disable all player-only outer skin layers.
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
