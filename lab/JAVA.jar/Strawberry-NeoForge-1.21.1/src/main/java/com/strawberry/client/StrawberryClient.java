package com.strawberry.client;

import com.strawberry.StrawberryMod;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value=StrawberryMod.MOD_ID, dist=Dist.CLIENT)
public final class StrawberryClient {
    public StrawberryClient(IEventBus modBus) {
        modBus.addListener(this::registerLayers);
        modBus.addListener(this::registerRenderers);
    }
    private void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) { event.registerLayerDefinition(RoundlingModel.LAYER, RoundlingModel::createBodyLayer); }
    private void registerRenderers(EntityRenderersEvent.RegisterRenderers event) { event.registerEntityRenderer(StrawberryMod.ROUNDLING.get(), RoundlingRenderer::new); }
}
