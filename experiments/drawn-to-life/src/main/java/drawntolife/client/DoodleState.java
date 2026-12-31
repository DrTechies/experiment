package drawntolife.client;

import drawntolife.Drawing;
import net.minecraft.client.renderer.entity.state.EntityRenderState;

public class DoodleState extends EntityRenderState {
    Drawing drawing;
    float walk, speed;
    boolean hurt;
}
