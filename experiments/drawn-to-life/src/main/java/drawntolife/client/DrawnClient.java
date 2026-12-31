package drawntolife.client;

import drawntolife.DrawnToLife;
import drawntolife.SketchbookItem;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.Minecraft;

public class DrawnClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(DrawnToLife.DOODLE, DoodleRenderer::new);
        SketchbookItem.openScreen = () -> Minecraft.getInstance().gui.setScreen(new DrawScreen());
    }
}
