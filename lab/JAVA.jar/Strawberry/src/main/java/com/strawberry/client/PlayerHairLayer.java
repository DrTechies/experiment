package com.strawberry.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

/**
 * Adds a slightly inflated, stepped 3D hairstyle using the player's actual skin texture.
 * The player controls the source pixels manually in the outer-head/hat region of their skin.
 */
public final class PlayerHairLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            Identifier.fromNamespaceAndPath("strawberry", "player_hair"), "main");

    private final ModelPart hair;

    public PlayerHairLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent,
                           net.minecraft.client.model.geom.EntityModelSet modelSet) {
        super(parent);
        this.hair = modelSet.bakeLayer(LAYER);
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        CubeDeformation soft = new CubeDeformation(0.18F);

        // Three stepped volumes create a softer silhouette while sampling the player's
        // own outer-head texture, so the colour and chosen hair design are retained.
        CubeListBuilder style = CubeListBuilder.create()
                .texOffs(32, 0).addBox(-4.45F, -8.65F, -4.45F,
                        8.9F, 2.6F, 8.9F, soft)
                .texOffs(32, 0).addBox(-3.55F, -10.15F, -3.55F,
                        7.1F, 2.0F, 7.1F, new CubeDeformation(0.22F))
                .texOffs(32, 0).addBox(-3.65F, -8.0F, -4.72F,
                        7.3F, 1.4F, 1.35F, new CubeDeformation(0.12F))
                .texOffs(32, 0).addBox(-4.48F, -7.6F, -3.5F,
                        1.15F, 2.7F, 5.2F, new CubeDeformation(0.10F))
                .texOffs(32, 0).addBox(3.33F, -7.6F, -3.5F,
                        1.15F, 2.7F, 5.2F, new CubeDeformation(0.10F));

        root.addOrReplaceChild("player_hair", style, net.minecraft.client.model.geom.PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light,
                       AvatarRenderState state, float yRot, float xRot) {
        // Keep the hair tied to the player's manual hat-layer visibility toggle.
        if (!state.showHat || state.isSpectator) {
            return;
        }

        poseStack.pushPose();
        getParentModel().head.translateAndRotate(poseStack);
        hair.translateAndRotate(poseStack);
        collector.submitModelPart(
                hair,
                poseStack,
                RenderTypes.entityCutoutZOffset(state.skin.body().texturePath()),
                light,
                OverlayTexture.NO_OVERLAY,
                null
        );
        poseStack.popPose();
    }
}
