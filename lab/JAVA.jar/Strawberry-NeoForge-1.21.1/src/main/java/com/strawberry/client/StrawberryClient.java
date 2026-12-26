package com.strawberry.client;

import com.strawberry.StrawberryMod;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = StrawberryMod.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class StrawberryClient {
    private StrawberryClient() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(StrawberryMod.ROUNDLING.get(), RoundlingRenderer::new);
    }

    @SubscribeEvent
    public static void registerHairLayerDefinition(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(PlayerHairLayer.LAYER, PlayerHairLayer::createLayer);
    }

    @SubscribeEvent
    public static void addPlayerHairLayer(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins()) {
            PlayerRenderer renderer = event.getSkin(skin);
            if (renderer != null) {
                renderer.addLayer(new PlayerHairLayer(renderer, event.getEntityModels()));
            }
        }
    }
}
