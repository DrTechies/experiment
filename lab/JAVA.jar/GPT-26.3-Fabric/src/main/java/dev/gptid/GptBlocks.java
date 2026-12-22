package dev.gptid;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

public final class GptBlocks {
    private static final Identifier ID = Identifier.fromNamespaceAndPath("gptid", "gpt_portal");
    private static final ResourceKey<Block> KEY = ResourceKey.create(Registries.BLOCK, ID);
    public static final Block GPT_PORTAL = Registry.register(BuiltInRegistries.BLOCK, ID,
        new Block(BlockBehaviour.Properties.of().setId(KEY).noCollision().noOcclusion()
            .strength(-1.0F).lightLevel(state -> 15)));
    private GptBlocks() {}
    public static void register() { /* class initialization registers the block */ }
}
