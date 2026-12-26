package com.strawberry.client;

import com.strawberry.entity.RoundlingEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.ResourceLocation;

public final class RoundlingModel extends HierarchicalModel<RoundlingEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("strawberry", "roundling"), "main");
    private final ModelPart root, body, head, leftArm, rightArm, leftLeg, rightLeg, hair;
    public RoundlingModel(ModelPart root) {
        this.root=root; body=root.getChild("body"); head=body.getChild("head"); leftArm=body.getChild("left_arm"); rightArm=body.getChild("right_arm"); leftLeg=root.getChild("left_leg"); rightLeg=root.getChild("right_leg"); hair=head.getChild("hair");
    }
    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh=new MeshDefinition(); PartDefinition root=mesh.getRoot();
        PartDefinition body=root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0,32).addBox(-4,-5,-2,8,7,4).texOffs(0,44).addBox(-3,-7,-2.5F,6,3,5), PartPose.offset(0,13,0));
        body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0,0).addBox(-4,-8,-4,8,8,8).texOffs(0,16).addBox(-4.5F,-8.5F,-4.5F,9,3,9), PartPose.offset(0,-6,0));
        body.getChild("head").addOrReplaceChild("hair", CubeListBuilder.create().texOffs(32,0).addBox(-4.5F,-9,-4.5F,9,3,9).texOffs(32,12).addBox(-3.5F,-10,-3.5F,7,2,7), PartPose.ZERO);
        body.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(0,56).addBox(-1,-1,-1.5F,3,7,3), PartPose.offset(-5,-3,0));
        body.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(12,56).addBox(-2,-1,-1.5F,3,7,3), PartPose.offset(5,-3,0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(24,56).addBox(-1.5F,0,-1.5F,3,6,3), PartPose.offset(-2,18,0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(36,56).addBox(-1.5F,0,-1.5F,3,6,3), PartPose.offset(2,18,0));
        return LayerDefinition.create(mesh,64,64);
    }
    @Override public ModelPart root(){ return root; }
    @Override public void setupAnim(RoundlingEntity entity,float limbSwing,float limbSwingAmount,float ageInTicks,float netHeadYaw,float headPitch) {
        head.yRot=netHeadYaw*(float)Math.PI/180F; head.xRot=headPitch*(float)Math.PI/180F;
        leftLeg.xRot=(float)Math.cos(limbSwing*0.6662F)*1.2F*limbSwingAmount; rightLeg.xRot=(float)Math.cos(limbSwing*0.6662F+(float)Math.PI)*1.2F*limbSwingAmount;
        leftArm.xRot=rightLeg.xRot*0.6F; rightArm.xRot=leftLeg.xRot*0.6F;
        body.y=13+(float)Math.sin(ageInTicks*0.12F)*0.18F; hair.zRot=(float)Math.sin(ageInTicks*0.15F)*0.04F;
    }
}
