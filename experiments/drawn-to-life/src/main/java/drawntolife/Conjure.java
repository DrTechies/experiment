package drawntolife;

import java.util.HashSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Block;

/** Turns a sketch into something in the world. Runs on the server. */
final class Conjure {
    static final int MAX_DOODLES = 8;

    static void run(ServerPlayer player, DrawPayload payload) {
        // only someone actually holding a sketchbook may do this
        if (!player.getItemInHand(InteractionHand.MAIN_HAND).is(DrawnToLife.SKETCHBOOK)
                && !player.getItemInHand(InteractionHand.OFF_HAND).is(DrawnToLife.SKETCHBOOK)) return;
        Drawing drawing = Drawing.decode(payload.drawing());
        if (drawing.strokes().isEmpty()) return;
        if (payload.bridge()) bridge(player, drawing);
        else creature(player, drawing);
    }

    private static void creature(ServerPlayer player, Drawing drawing) {
        ServerLevel level = (ServerLevel) player.level();
        List<Doodle> mine = level.getEntitiesOfClass(Doodle.class, player.getBoundingBox().inflate(128), d -> d.ownedBy(player));
        if (mine.size() >= MAX_DOODLES) {
            player.sendSystemMessage(Component.literal("You already have " + MAX_DOODLES + " doodles. Sneak and right-click one with the sketchbook to erase it."));
            return;
        }
        Doodle doodle = DrawnToLife.DOODLE.create(level, EntitySpawnReason.MOB_SUMMONED);
        if (doodle == null) return;
        Direction facing = player.getDirection();
        doodle.setPos(player.getX() + facing.getStepX() * 3, player.getY() + 0.2, player.getZ() + facing.getStepZ() * 3);
        doodle.bringToLife(drawing, player);
        level.addFreshEntity(doodle);
        poof(level, doodle.blockPosition());
    }

    private static void bridge(ServerPlayer player, Drawing drawing) {
        ServerLevel level = (ServerLevel) player.level();
        Direction forward = player.getDirection();
        Direction side = forward.getClockWise();
        // the left-most point of the sketch starts at the player's feet
        int[] start = null;
        for (Drawing.Stroke s : drawing.strokes())
            for (int[] p : s.points()) if (start == null || p[0] < start[0]) start = p;
        BlockPos anchor = player.blockPosition().below().relative(forward);
        HashSet<BlockPos> placed = new HashSet<>();
        for (Drawing.Stroke s : drawing.strokes()) {
            Block block = BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(Drawing.INK_NAME[s.color()] + "_concrete"));
            for (int i = 0; i < s.points().size(); i++) {
                int[] a = s.points().get(i), b = s.points().get(Math.min(i + 1, s.points().size() - 1));
                int steps = Math.max(1, Math.max(Math.abs(b[0] - a[0]), Math.abs(b[1] - a[1])));
                for (int k = 0; k <= steps; k++) {
                    double x = a[0] + (b[0] - a[0]) * (double) k / steps, y = a[1] + (b[1] - a[1]) * (double) k / steps;
                    int along = (int) Math.round((x - start[0]) * 0.4), up = (int) Math.round((start[1] - y) * 0.4);
                    for (int w = -1; w <= 1; w++) {
                        BlockPos pos = anchor.relative(forward, along).relative(side, w).above(up);
                        // only fills empty space, so a sketch can never wreck a build
                        if (level.getBlockState(pos).canBeReplaced() && level.setBlockAndUpdate(pos, block.defaultBlockState())) placed.add(pos);
                    }
                }
            }
        }
        if (!placed.isEmpty()) poof(level, anchor.above());
        player.sendSystemMessage(Component.literal("Drew " + placed.size() + " blocks."));
    }

    private static void poof(ServerLevel level, BlockPos at) {
        level.sendParticles(ParticleTypes.POOF, at.getX() + 0.5, at.getY() + 0.8, at.getZ() + 0.5, 30, 0.6, 0.6, 0.6, 0.02);
        level.playSound(null, at, SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1f, 0.8f);
    }
}
