package com.strawberry.client;

import com.geckolib.renderer.GeoEntityRenderer;
import com.strawberry.StrawberryMod;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

public final class StrawberryClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(
                StrawberryMod.ROUNDLING,
                context -> new GeoEntityRenderer<>(context, StrawberryMod.ROUNDLING)
        );
    }
}
