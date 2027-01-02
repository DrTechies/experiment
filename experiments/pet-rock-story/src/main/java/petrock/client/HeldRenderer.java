package petrock.client;

import com.geckolib.renderer.GeoItemRenderer;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import net.minecraft.client.Minecraft;
import petrock.RockItem;

public class HeldRenderer extends GeoItemRenderer<RockItem> {
    public HeldRenderer() { super(new RockModel<RockItem>()); }

    @Override
    public void addRenderData(RockItem item, RenderData data, GeoRenderState state, float partial) {
        RockClient.Eyes e = RockClient.HAND;
        state.addGeckolibData(Pose.PUPILS, new float[] {e.left.x(partial), e.left.y(partial), e.right.x(partial), e.right.y(partial)});
        var player = Minecraft.getInstance().player;
        state.addGeckolibData(Pose.WET, player != null && player.isInWaterOrRain());
        state.addGeckolibData(Pose.HAT, -1f);
        state.addGeckolibData(Pose.LOOK, StoryClient.look());
    }

    @Override
    public void adjustModelBonesForRender(RenderPassInfo<GeoRenderState> pass, BoneSnapshots bones) {
        RockModel.pose(pass.renderState(), bones);
    }
}
