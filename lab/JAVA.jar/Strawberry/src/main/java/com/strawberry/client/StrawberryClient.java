package com.strawberry.client;

import com.geckolib.renderer.GeoEntityRenderer;
import com.strawberry.StrawberryMod;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.world.entity.EntityTypes;

public final class StrawberryClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(
                StrawberryMod.ROUNDLING,
                context -> new GeoEntityRenderer<>(context, StrawberryMod.ROUNDLING)
        );

        // Reuse the player's actual skin texture: the outer-head skin layer is the
        // manually editable source for hair colour/style. No gender or appearance
        // is inferred by the mod.
        ModelLayerRegistry.registerModelLayer(PlayerHairLayer.LAYER, PlayerHairLayer::createLayer);
        LivingEntityRenderLayerRegistrationCallback.EVENT.register(
                (entityType, renderer, registrationHelper, context) -> {
                    if (entityType == EntityTypes.PLAYER && renderer instanceof AvatarRenderer<?> avatar) {
                        registrationHelper.register(new PlayerHairLayer(avatar, context.getModelSet()));
                    }
                }
        );
    }
}
