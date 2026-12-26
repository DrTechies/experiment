package com.strawberry.client;

import com.strawberry.entity.RoundlingEntity;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

public final class RoundlingRenderer extends MobRenderer<RoundlingEntity, RoundlingModel> {
    private static final ResourceLocation TEXTURE=ResourceLocation.fromNamespaceAndPath("strawberry","textures/entity/roundling.png");
    public RoundlingRenderer(EntityRendererProvider.Context context) { super(context,new RoundlingModel(context.bakeLayer(RoundlingModel.LAYER)),0.38F); }
    @Override public ResourceLocation getTextureLocation(RoundlingEntity entity) { return TEXTURE; }
}
