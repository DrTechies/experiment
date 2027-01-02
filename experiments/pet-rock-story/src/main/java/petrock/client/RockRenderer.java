package petrock.client;

import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import petrock.PetRock;
import petrock.Rock;

public class RockRenderer<R extends LivingEntityRenderState & GeoRenderState> extends GeoEntityRenderer<Rock, R> {
    public RockRenderer(EntityRendererProvider.Context context) {
        super(context, new RockModel<Rock>());
        shadowRadius = 0.4f;
    }

    @Override
    public void addRenderData(Rock rock, Void nothing, R state, float partial) {
        RockClient.Eyes eyes = RockClient.EYES.computeIfAbsent(rock, r -> new RockClient.Eyes());
        state.addGeckolibData(Pose.PUPILS, new float[] {eyes.left.x(partial), eyes.left.y(partial), eyes.right.x(partial), eyes.right.y(partial)});
        state.addGeckolibData(Pose.WET, rock.wet());
        state.addGeckolibData(Pose.LOOK, rock.look());
        int party = rock.birthday();
        float hat = -1;
        if (party >= 0) {
            float t = Math.min(1, (party + partial) / Rock.FALL_TICKS);
            hat = (1 - t * t) * 128; // eight blocks up, straight down onto him
        }
        state.addGeckolibData(Pose.HAT, hat);
    }

    @Override
    public void adjustModelBonesForRender(RenderPassInfo<R> pass, BoneSnapshots bones) {
        RockModel.pose(pass.renderState(), bones);
    }
}
