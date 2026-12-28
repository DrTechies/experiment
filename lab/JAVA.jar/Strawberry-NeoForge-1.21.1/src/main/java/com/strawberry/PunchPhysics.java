package com.strawberry;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** One press is one punch; damage scales with block hardness, following Strawberry 2.6. */
final class PunchPhysics {
    private record Target(UUID player, BlockPos pos) {}
    private static final Map<Target, Float> DAMAGE = new HashMap<>();
    private PunchPhysics() {}

    static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        Player player = event.getEntity();
        if (player.isCreative() || player.isSpectator()) return;

        Level level = event.getLevel();
        if (level.isClientSide()) {
            if (event.getAction() == PlayerInteractEvent.LeftClickBlock.Action.CLIENT_HOLD) {
                event.setCanceled(true);
            }
            return;
        }

        event.setCanceled(true);
        if (event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START) return;
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer serverPlayer)) return;

        BlockPos pos = event.getPos();
        if (serverPlayer.getEyePosition().distanceToSqr(Vec3.atCenterOf(pos)) > 42.0) return;
        BlockState state = server.getBlockState(pos);
        if (state.isAir()) return;

        float hardness = state.getDestroySpeed(server, pos);
        if (hardness < 0.0F) return;

        String blockName = state.getBlock().getDescriptionId().toLowerCase(java.util.Locale.ROOT);
        boolean log = state.is(BlockTags.LOGS);
        boolean glass = blockName.contains("glass");
        ItemStack tool = serverPlayer.getMainHandItem();
        float toolSpeed = Math.max(1.0F, tool.getDestroySpeed(state));
        float required = log ? 4.0F : glass ? 2.0F : Math.max(0.5F, hardness * 3.0F / toolSpeed);

        Target target = new Target(serverPlayer.getUUID(), pos.immutable());
        float current = DAMAGE.getOrDefault(target, 0.0F) + 1.0F;
        server.playSound(null, pos, state.getSoundType().getHitSound(), SoundSource.BLOCKS, 1.0F, 0.8F);

        if (current >= required) {
            DAMAGE.remove(target);
            server.destroyBlockProgress(serverPlayer.getId(), pos, -1);
            server.destroyBlock(pos, true, serverPlayer);
        } else {
            DAMAGE.put(target, current);
            server.destroyBlockProgress(serverPlayer.getId(), pos,
                    Math.max(0, Math.min(9, (int) (current / required * 9.0F))));
        }
    }
}