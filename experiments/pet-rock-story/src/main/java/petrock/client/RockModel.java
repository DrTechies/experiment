package petrock.client;

import com.geckolib.animatable.GeoAnimatable;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.GeoRenderState;
import net.minecraft.resources.Identifier;

public class RockModel<T extends GeoAnimatable> extends GeoModel<T> {
    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath("petrock", path); }

    @Override
    public Identifier getModelResource(GeoRenderState state) { return id("rock"); }

    @Override
    public Identifier getTextureResource(GeoRenderState state) {
        if (state.getOrDefaultGeckolibData(Pose.LOOK, 0) == 1) return id("textures/rock_moss.png");
        return id(state.getOrDefaultGeckolibData(Pose.WET, false) ? "textures/rock_wet.png" : "textures/rock.png");
    }

    @Override
    public Identifier getAnimationResource(T animatable) { return id("rock"); }

    /** slide the pupils, and put the hat wherever it has fallen to */
    static void pose(GeoRenderState state, BoneSnapshots bones) {
        float[] p = state.getOrDefaultGeckolibData(Pose.PUPILS, new float[] {0, -1, 0, -1});
        bones.ifPresent("pupil_left", b -> b.setTranslation(p[0] * 0.75f, p[1] * 0.75f, 0));
        bones.ifPresent("pupil_right", b -> b.setTranslation(p[2] * 0.75f, p[3] * 0.75f, 0));
        float hat = state.getOrDefaultGeckolibData(Pose.HAT, -1f);
        bones.ifPresent("hat", b -> {
            if (hat < 0) b.skipRender(true).skipChildrenRender(true);
            else b.setTranslation(0, hat, 0);
        });
    }
}
