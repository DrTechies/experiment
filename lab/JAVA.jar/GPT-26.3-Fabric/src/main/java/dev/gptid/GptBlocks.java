package dev.gptid;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** Registered portal blocks. gptid:stone is the obtainable block used as the portal interior. */
public final class GptBlocks {
    private static final Identifier PORTAL_ID = Identifier.fromNamespaceAndPath("gptid", "gpt_portal");
    private static final ResourceKey<Block> PORTAL_KEY = ResourceKey.create(Registries.BLOCK, PORTAL_ID);

    private static final Identifier STONE_ID = Identifier.fromNamespaceAndPath("gptid", "stone");
    private static final ResourceKey<Block> STONE_KEY = ResourceKey.create(Registries.BLOCK, STONE_ID);
    private static final ResourceKey<Item> STONE_ITEM_KEY = ResourceKey.create(Registries.ITEM, STONE_ID);

    public static final Block GPT_PORTAL = Registry.register(BuiltInRegistries.BLOCK, PORTAL_ID,
        new Block(BlockBehaviour.Properties.of().setId(PORTAL_KEY).noCollision().noOcclusion()
            .strength(-1.0F).lightLevel(state -> 15)));

    public static final Block GPT_STONE = Registry.register(BuiltInRegistries.BLOCK, STONE_ID,
        new Block(BlockBehaviour.Properties.of().setId(STONE_KEY).noCollision().noOcclusion()
            .strength(-1.0F).lightLevel(state -> 15)));

    /** Inventory/command item: /give @s gptid:stone */
    public static final BlockItem GPT_STONE_ITEM = Registry.register(BuiltInRegistries.ITEM, STONE_ID,
        new BlockItem(GPT_STONE, new Item.Properties().setId(STONE_ITEM_KEY)));

    private GptBlocks() {}
    public static void register() { /* class initialization registers blocks and item */ }
}
