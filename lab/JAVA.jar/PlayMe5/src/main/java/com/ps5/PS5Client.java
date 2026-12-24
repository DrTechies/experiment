package com.ps5;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;

public final class PS5Client implements ClientModInitializer {
    private static final Block TV_SCREEN = BuiltInRegistries.BLOCK.get(
            Identifier.fromNamespaceAndPath("minecraft", "black_concrete"))
            .orElseThrow().value();
    static boolean powered;
    private static BlockPos tv;
    private static BlockPos sofa;
    private int age;

    @Override
    public void onInitializeClient() {
        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath("ps5mod", "console"));
        KeyMapping power = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.ps5mod.power", InputConstants.Type.KEYBOARD, InputConstants.KEY_E, category));
        KeyMapping sit = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.ps5mod.sit", InputConstants.Type.KEYBOARD, InputConstants.KEY_G, category));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player == null || mc.level == null) return;
            if (age++ % 10 == 0) refreshRoom(mc);

            boolean e = false;
            boolean g = false;
            while (power.consumeClick()) e = true;
            while (sit.consumeClick()) g = true;

            if (e) {
                powered = !powered;
                if (powered) mc.setScreenAndShow(new ConsoleScreen());
                else mc.gui.setScreen(null);
            }

            if (g) {
                // Re-scan immediately so pressing G never uses stale room coordinates.
                refreshRoom(mc);
                if (tv == null) {
                    mc.player.sendOverlayMessage(
                            Component.literal("No PlayMe5 TV found. Make sure the living room has been built with /ps5house."));
                    return;
                }

                if (sofa == null || sofa.distSqr(mc.player.blockPosition()) > 16.0 * 16.0) {
                    mc.player.sendOverlayMessage(
                            Component.literal("Get closer to the sofa in your PlayMe5 living room."));
                    return;
                }

                double dx = tv.getX() + 0.5 - mc.player.getX();
                double dz = tv.getZ() + 0.5 - mc.player.getZ();
                double dy = tv.getY() + 1.25 - mc.player.getEyeY();
                mc.player.setYRot((float) Math.toDegrees(Math.atan2(-dx, dz)));
                mc.player.setXRot((float) -Math.toDegrees(Math.atan2(
                        dy, Math.sqrt(dx * dx + dz * dz))));

                if (!powered) {
                    powered = true;
                }
                mc.player.connection.sendCommand(
                        "ps5sit " + sofa.getX() + " " + sofa.getY() + " " + sofa.getZ());
                mc.setScreenAndShow(new ConsoleScreen());
            }
        });

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("ps5mod", "prompt"), (graphics, delta) -> {
            Minecraft mc = Minecraft.getInstance();
            if (tv == null || mc.gui.screen() != null) return;
            String prompt = powered
                    ? "PLAYME5  ON  |  [G] Sit on sofa  |  [E] Power off"
                    : "[E] Turn on PlayMe5  |  [G] Sit on sofa";
            graphics.fill(graphics.guiWidth() / 2 - 160, 18,
                    graphics.guiWidth() / 2 + 160, 38, 0xC0061830);
            graphics.centeredText(mc.font, prompt, graphics.guiWidth() / 2, 24, 0xFFEAF7FF);
        });
    }

    private static void refreshRoom(Minecraft mc) {
        tv = findTv(mc);
        sofa = findSofa(mc);
    }

    private static BlockPos findSofa(Minecraft mc) {
        BlockPos at = mc.player.blockPosition(), best = null;
        // House placement puts the sofa roughly 7–9 blocks from the initial spawn point.
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-14, -2, -14), at.offset(14, 3, 14))) {
            if (mc.level.getBlockState(pos).is(Blocks.OAK_STAIRS)
                    && (best == null || pos.distSqr(at) < best.distSqr(at))) {
                best = pos.immutable();
            }
        }
        return best;
    }

    private static BlockPos findTv(Minecraft mc) {
        BlockPos at = mc.player.blockPosition();
        long x = 0, y = 0, z = 0, count = 0;
        // The TV is at the far wall: about 11 blocks from the player spawn position.
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-16, -3, -16), at.offset(16, 8, 16))) {
            BlockState state = mc.level.getBlockState(pos);
            if (state.is(TV_SCREEN)) {
                x += pos.getX();
                y += pos.getY();
                z += pos.getZ();
                count++;
            }
        }
        if (count < 6) return null;
        return new BlockPos((int) Math.round(x / (double) count),
                (int) Math.round(y / (double) count),
                (int) Math.round(z / (double) count));
    }
}
