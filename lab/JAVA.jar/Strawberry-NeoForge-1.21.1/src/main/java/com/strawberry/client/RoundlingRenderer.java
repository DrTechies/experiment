package com.strawberry.client;

import com.strawberry.entity.RoundlingEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public final class RoundlingRenderer extends GeoEntityRenderer<RoundlingEntity> {
    public RoundlingRenderer(EntityRendererProvider.Context context) {
        super(context, new RoundlingGeoModel());
        this.shadowRadius = 0.38F;
    }
}
