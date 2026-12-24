package com.playme5.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

public final class PlayMe5Client implements ClientModInitializer {
    private static final KeyMapping.Category CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath("playme5", "console"));

    private static KeyMapping powerKey;
    private static KeyMapping sofaKey;

    @Override
    public void onInitializeClient() {
        powerKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.playme5.power",
                InputConstants.Type.KEYBOARD,
                InputConstants.KEY_E,
                CATEGORY
        ));
        sofaKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.playme5.sofa",
                InputConstants.Type.KEYBOARD,
                InputConstants.KEY_G,
                CATEGORY
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.gui.screen() != null) {
                return;
            }
            while (powerKey.consumeClick()) {
                client.setScreenAndShow(new PlayMe5Screen(false));
            }
            while (sofaKey.consumeClick()) {
                client.setScreenAndShow(new PlayMe5Screen(true));
            }
        });
    }
}
