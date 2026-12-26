package potato;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Cracking pickaxes, roots found by digging, and leaves left lying on the ground. */
public class Extras implements ModInitializer {
    @Override
    public void onInitialize() {
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, be) -> {
            if (!(world instanceof ServerLevel level) || player.isCreative()) return;

            // a worn pickaxe sheds more and more pieces
            ItemStack tool = player.getMainHandItem();
            if (tool.is(net.minecraft.tags.ItemTags.PICKAXES) && tool.getMaxDamage() > 0) {
                float worn = (float) tool.getDamageValue() / tool.getMaxDamage();
                if (worn > 0.4f) {
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COBBLESTONE.defaultBlockState()),
                            player.getX(), player.getEyeY() - 0.5, player.getZ(), (int) (worn * 20), 0.2, 0.2, 0.2, 0.0);
                }
            }

            // digging near a tree can turn up its roots
            if (state.is(BlockTags.DIRT) && level.getRandom().nextInt(4) == 0) {
                for (BlockPos near : BlockPos.betweenClosed(pos.offset(-3, 1, -3), pos.offset(3, 3, 3))) {
                    if (level.getBlockState(near).is(BlockTags.LOGS)) {
                        Block.popResource(level, pos, new ItemStack(Items.HANGING_ROOTS));
                        break;
                    }
                }
            }
        });
    }

    /** Scatters leaf litter on the ground around a felled tree. */
    static void scatterLeaves(ServerLevel level, BlockPos base) {
        for (int i = 0; i < 24; i++) {
            BlockPos spot = base.offset(level.getRandom().nextInt(9) - 4, 3, level.getRandom().nextInt(9) - 4);
            for (int down = 0; down < 6; down++, spot = spot.below()) {
                if (level.getBlockState(spot).isAir() && level.getBlockState(spot.below()).is(BlockTags.DIRT)) {
                    level.setBlock(spot, Blocks.LEAF_LITTER.defaultBlockState(), 3);
                    break;
                }
            }
        }
    }
}
