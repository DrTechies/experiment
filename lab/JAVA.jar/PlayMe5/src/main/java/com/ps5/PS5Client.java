package com.ps5;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

public final class PS5Client implements ClientModInitializer {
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
            if (age++ % 40 == 0) refreshRoom(mc);

            boolean e = false;
            boolean g = false;
            while (power.consumeClick()) e = true;
            while (sit.consumeClick()) g = true;

            if (e) {
                powered = !powered;
                if (powered) mc.setScreenAndShow(new ConsoleScreen());
                else if (mc.gui.screen() != null) mc.gui.setScreen(null);
            }

            if (g) {
                // Force a fresh search when the user presses G; never rely on stale coordinates.
                refreshRoom(mc);
                if (tv == null) {
                    mc.player.sendOverlayMessage(Component.literal(
                            "PlayMe5 TV not found nearby. Build the living room with /ps5house."));
                    return;
                }
                if (sofa == null) {
                    mc.player.sendOverlayMessage(Component.literal(
                            "TV found, but its sofa was not detected. Run /ps5house in a clear area."));
                    return;
                }

                double dx = tv.getX() + 0.5 - mc.player.getX();
                double dz = tv.getZ() + 0.5 - mc.player.getZ();
                double dy = tv.getY() + 1.25 - mc.player.getEyeY();
                mc.player.setYRot((float) Math.toDegrees(Math.atan2(-dx, dz)));
                mc.player.setXRot((float) -Math.toDegrees(Math.atan2(
                        dy, Math.sqrt(dx * dx + dz * dz))));

                if (!powered) powered = true;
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
        sofa = tv == null ? null : findSofa(mc, tv);
    }

    private static BlockPos findSofa(Minecraft mc, BlockPos screen) {
        BlockPos best = null;
        int bestCluster = 0;
        double bestDistance = Double.MAX_VALUE;

        // The sofa is deliberately searched relative to the detected TV rather than
        // relative to the player's feet. This works after the player walks around the room.
        for (BlockPos pos : BlockPos.betweenClosed(
                screen.offset(-9, -8, -9), screen.offset(9, 5, 9))) {
            if (!isSofaBlock(mc.level.getBlockState(pos))) continue;

            BlockPos candidate = pos.immutable();
            int cluster = 0;
            for (BlockPos other : BlockPos.betweenClosed(
                    candidate.offset(-2, -1, -2), candidate.offset(2, 1, 2))) {
                if (isSofaBlock(mc.level.getBlockState(other))) cluster++;
            }
            double distance = candidate.distSqr(screen);
            if (cluster > bestCluster || (cluster == bestCluster && distance < bestDistance)) {
                best = candidate;
                bestCluster = cluster;
                bestDistance = distance;
            }
        }
        return best;
    }

    private static boolean isSofaBlock(BlockState state) {
        // Current layout uses oak stairs; earlier generated rooms used brown wool.
        return state.is(Blocks.OAK_STAIRS) || state.is(Blocks.WOOL.brown());
    }

    private static BlockPos findTv(Minecraft mc) {
        BlockPos at = mc.player.blockPosition();
        List<BlockPos> candidates = new ArrayList<>();

        // The generated room is near spawn, but search a generous radius so a small
        // amount of player movement does not make the TV disappear from detection.
        for (BlockPos pos : BlockPos.betweenClosed(
                at.offset(-24, -8, -24), at.offset(24, 16, 24))) {
            if (mc.level.getBlockState(pos).is(Blocks.CONCRETE.black())) {
                candidates.add(pos.immutable());
            }
        }
        if (candidates.size() < 3) return null;

        BlockPos best = null;
        int bestCluster = 0;
        double bestDistance = Double.MAX_VALUE;
        for (BlockPos candidate : candidates) {
            int cluster = 0;
            long sumX = 0, sumY = 0, sumZ = 0;
            for (BlockPos other : candidates) {
                if (Math.abs(other.getX() - candidate.getX()) <= 4
                        && Math.abs(other.getY() - candidate.getY()) <= 3
                        && Math.abs(other.getZ() - candidate.getZ()) <= 2) {
                    cluster++;
                    sumX += other.getX();
                    sumY += other.getY();
                    sumZ += other.getZ();
                }
            }
            double distance = candidate.distSqr(at);
            if (cluster > bestCluster || (cluster == bestCluster && distance < bestDistance)) {
                best = new BlockPos(
                        (int) Math.round(sumX / (double) cluster),
                        (int) Math.round(sumY / (double) cluster),
                        (int) Math.round(sumZ / (double) cluster));
                bestCluster = cluster;
                bestDistance = distance;
            }
        }
        // Three connected blocks supports both the current 5x3 TV and the original 3-block TV.
        return bestCluster >= 3 ? best : null;
    }
}
