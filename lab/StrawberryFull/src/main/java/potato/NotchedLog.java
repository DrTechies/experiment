package potato;

import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** A trunk with a real gash cut into it; deeper with each stage. */
public class NotchedLog extends Block {
    public enum Wood implements StringRepresentable {
        OAK, SPRUCE, BIRCH, JUNGLE, ACACIA, DARK_OAK, MANGROVE, CHERRY, PALE_OAK;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static final EnumProperty<Wood> WOOD = EnumProperty.create("wood", Wood.class);
    public static final IntegerProperty STAGE = IntegerProperty.create("stage", 1, 3);
    private static final ResourceKey<Block> KEY = ResourceKey.create(Registries.BLOCK,
            Identifier.fromNamespaceAndPath("strawberry_mod", "notched_log"));
    static Block block;

    public static final class Loader implements ModInitializer {
        @Override
        public void onInitialize() {
            block = Registry.register(BuiltInRegistries.BLOCK, KEY, new NotchedLog(BlockBehaviour.Properties.of()
                    .setId(KEY).strength(2.0f).sound(SoundType.WOOD).noOcclusion()));
        }
    }

    private NotchedLog(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(WOOD, Wood.OAK).setValue(STAGE, 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WOOD, STAGE);
    }

    /** The notched version of an upright log, or null if there is none for it. */
    static Wood woodOf(BlockState state) {
        if (!state.hasProperty(RotatedPillarBlock.AXIS)
                || state.getValue(RotatedPillarBlock.AXIS) != net.minecraft.core.Direction.Axis.Y) return null;
        Identifier id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        for (Wood wood : Wood.values())
            if (id.getNamespace().equals("minecraft") && id.getPath().equals(wood.getSerializedName() + "_log")) return wood;
        return null;
    }

    static BlockState original(BlockState notched) {
        Wood wood = notched.getValue(WOOD);
        return BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(wood.getSerializedName() + "_log"))
                .defaultBlockState();
    }
}
