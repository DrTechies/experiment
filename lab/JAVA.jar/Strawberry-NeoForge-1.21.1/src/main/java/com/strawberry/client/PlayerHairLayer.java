package com.strawberry.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.PlayerModelPart;

/**
 * Adds a softly stepped 3D hairstyle. It samples the player's own skin texture's
 * outer-head (hat) UV area, so players retain control of the hair colour/style.
 */
public final class PlayerHairLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath("strawberry", "player_hair"), "main");

    private final ModelPart hair;

    public PlayerHairLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent,
                           net.minecraft.client.model.geom.EntityModelSet modelSet) {
        super(parent);
        this.hair = modelSet.bakeLayer(LAYER);
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        CubeDeformation soft = new CubeDeformation(0.18F);

        CubeListBuilder style = CubeListBuilder.create()
                .texOffs(32, 0).addBox(-4.45F, -8.65F, -4.45F, 8.9F, 2.6F, 8.9F, soft)
                .texOffs(32, 0).addBox(-3.55F, -10.15F, -3.55F, 7.1F, 2.0F, 7.1F, new CubeDeformation(0.22F))
                .texOffs(32, 0).addBox(-3.65F, -8.0F, -4.72F, 7.3F, 1.4F, 1.35F, new CubeDeformation(0.12F))
                .texOffs(32, 0).addBox(-4.48F, -7.6F, -3.5F, 1.15F, 2.7F, 5.2F, new CubeDeformation(0.10F))
                .texOffs(32, 0).addBox(3.33F, -7.6F, -3.5F, 1.15F, 2.7F, 5.2F, new CubeDeformation(0.10F));

        root.addOrReplaceChild("player_hair", style, PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                       AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        if (!player.isModelPartShown(PlayerModelPart.HAT) || player.isSpectator()) {
            return;
        }

        poseStack.pushPose();
        getParentModel().head.translateAndRotate(poseStack);
        hair.render(poseStack, buffer.getBuffer(RenderType.entityCutout(player.getSkinTextureLocation())),
                packedLight, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
    }
}
