package weatherdisasters;

import java.util.ArrayDeque;
import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

/** Works out whether a spot is sealed off from the weather by full blocks. */
public final class Shelter {
    private static final int LIMIT = 2500;

    public static boolean sealed(Level level, BlockPos start) {
        if (level.canSeeSky(start)) return false;
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        HashSet<BlockPos> seen = new HashSet<>();
        open.add(start);
        seen.add(start);
        while (!open.isEmpty()) {
            BlockPos at = open.poll();
            for (Direction side : Direction.values()) {
                BlockPos next = at.relative(side);
                if (seen.contains(next) || blocks(level, next)) continue;
                if (level.canSeeSky(next) || seen.size() >= LIMIT) return false;
                seen.add(next);
                open.add(next);
            }
        }
        return true;
    }

    public static boolean blocks(Level level, BlockPos pos) {
        return level.getBlockState(pos).isCollisionShapeFullBlock(level, pos);
    }
}
