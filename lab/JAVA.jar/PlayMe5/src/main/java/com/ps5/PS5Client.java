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
import net.minecraft.resources.Identifier;

public final class PS5Client implements ClientModInitializer {
    static boolean powered;
    private static BlockPos tv;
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
            if (age++ % 10 == 0) tv = findTv(mc);

            boolean e = false;
            boolean g = false;
            while (power.consumeClick()) e = true;
            while (sit.consumeClick()) g = true;

            if (e) {
                powered = !powered;
                if (powered) mc.setScreenAndShow(new ConsoleScreen());
                else mc.gui.setScreen(null);
            }

            if (g && tv != null) {
                double dx = tv.getX() + 0.5 - mc.player.getX();
                double dz = tv.getZ() + 0.5 - mc.player.getZ();
                double dy = tv.getY() + 0.5 - mc.player.getEyeY();
                mc.player.setYRot((float) Math.toDegrees(Math.atan2(-dx, dz)));
                mc.player.setXRot((float) -Math.toDegrees(Math.atan2(
                        dy, Math.sqrt(dx * dx + dz * dz))));
                BlockPos seat = findSofa(mc);
                if (seat != null) {
                    if (!powered) powered = true;
                    mc.player.connection.sendCommand(
                            "ps5sit " + seat.getX() + " " + seat.getY() + " " + seat.getZ());
                    mc.setScreenAndShow(new ConsoleScreen());
                }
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

    private static BlockPos findSofa(Minecraft mc) {
        BlockPos at = mc.player.blockPosition(), best = null;
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-6, -1, -6), at.offset(6, 1, 6))) {
            if (BuiltInRegistries.BLOCK.getKey(mc.level.getBlockState(pos).getBlock())
                    .getPath().endsWith("_stairs")
                    && (best == null || pos.distSqr(at) < best.distSqr(at))) {
                best = pos.immutable();
            }
        }
        return best;
    }

    private static BlockPos findTv(Minecraft mc) {
        BlockPos at = mc.player.blockPosition();
        long x = 0, y = 0, z = 0, count = 0;
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-6, -1, -6), at.offset(6, 5, 6))) {
            if (BuiltInRegistries.BLOCK.getKey(mc.level.getBlockState(pos).getBlock())
                    .getPath().equals("black_concrete")) {
                x += pos.getX();
                y += pos.getY();
                z += pos.getZ();
                count++;
            }
        }
        return count < 6 ? null : new BlockPos(
                (int) Math.floorDiv(x, count),
                (int) Math.floorDiv(y, count),
                (int) Math.floorDiv(z, count));
    }
}
