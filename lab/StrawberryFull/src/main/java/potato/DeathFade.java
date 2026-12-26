package potato;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** No death menu: fade to black, respawn, and come back in third person (F5 changes it). */
public class DeathFade implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.gui.screen() instanceof DeathScreen) client.gui.setScreen(new Fade());
        });
    }

    private static class Fade extends Screen {
        private int ticks;

        Fade() { super(Component.literal("")); }

        @Override
        public void tick() {
            ticks++;
            Minecraft client = Minecraft.getInstance();
            if (client.player == null) return;
            if (ticks >= 80 && ticks % 20 == 0 && client.player.isDeadOrDying()) client.player.respawn();
            if (ticks > 80 && !client.player.isDeadOrDying()) {
                client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                client.gui.setScreen(null);
            }
        }

        @Override
        public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
            int alpha = (int) Math.min(255, (ticks + delta) * 255 / 60);
            g.fill(0, 0, width, height, alpha << 24);
        }

        @Override
        public boolean shouldCloseOnEsc() { return false; }

        @Override
        public boolean isPauseScreen() { return false; }
    }
}
