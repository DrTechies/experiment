package com.strawberry.client;

import com.strawberry.entity.RoundlingEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public final class RoundlingGeoModel extends GeoModel<RoundlingEntity> {
    private static final ResourceLocation MODEL =
            ResourceLocation.fromNamespaceAndPath("strawberry", "geo/entity/roundling.geo.json");
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath("strawberry", "textures/entity/roundling.png");
    private static final ResourceLocation ANIMATION =
            ResourceLocation.fromNamespaceAndPath("strawberry", "animations/entity/roundling.animation.json");

    @Override
    public ResourceLocation getModelResource(RoundlingEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(RoundlingEntity animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(RoundlingEntity animatable) {
        return ANIMATION;
    }
}
