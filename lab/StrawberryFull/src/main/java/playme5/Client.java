package playme5;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;

public class Client implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        KeyMapping sit = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.playme5.sit", InputConstants.Type.KEYBOARD, InputConstants.KEY_G, KeyMapping.Category.MISC));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            Screen screen = client.gui.screen();
            // E normally opens the inventory; while looking at the TV it powers the console instead
            if ((screen instanceof InventoryScreen || screen instanceof CreativeModeInventoryScreen) && looking(client, true)) {
                client.gui.setScreen(new TvScreen(true));
            }
            while (sit.consumeClick()) {
                if (client.gui.screen() == null && (looking(client, true) || looking(client, false)))
                {
                    client.player.connection.sendCommand("playme5 sit");
                    client.gui.setScreen(new TvScreen(false));
                }
            }
        });
    }

    private static boolean looking(Minecraft client, boolean tv) {
        if (client.level == null || !(client.hitResult instanceof BlockHitResult hit)) return false;
        return client.level.getBlockState(hit.getBlockPos()).is(tv ? Blocks.OBSIDIAN : Blocks.SMOOTH_QUARTZ);
    }
}
