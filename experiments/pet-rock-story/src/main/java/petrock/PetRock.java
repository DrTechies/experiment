package petrock;

import com.mojang.serialization.Codec;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

public class PetRock implements ModInitializer {
    /** 30 hidden hearts. Nothing ever adds to this; only dying gives a player a fresh set. */
    public static final int FULL = 60;
    public static AttachmentType<Integer> HEARTS;
    public static EntityType<Rock> ROCK;
    public static RockItem ROCK_ITEM;
    public static Block CAKE;
    public static Item CAKE_ITEM;
    /** game time at which the latest birthday began */
    public static long birthdayStart = Long.MIN_VALUE / 2;
    private static Boolean wasNight;

    static Identifier id(String path) { return Identifier.fromNamespaceAndPath("petrock", path); }

    public static int hearts(ServerPlayer player) { return player.getAttachedOrElse(HEARTS, FULL); }

    @Override
    public void onInitialize() {
        HEARTS = AttachmentRegistry.create(id("hearts"), b -> b.persistent(Codec.INT));

        ResourceKey<EntityType<?>> rock = ResourceKey.create(Registries.ENTITY_TYPE, id("rock"));
        ROCK = Registry.register(BuiltInRegistries.ENTITY_TYPE, rock,
                EntityType.Builder.of(Rock::new, MobCategory.MISC).sized(0.75f, 0.6f).clientTrackingRange(10).updateInterval(1).build(rock));
        FabricDefaultAttributeRegistry.register(ROCK, Rock.attributes());

        ResourceKey<Item> item = ResourceKey.create(Registries.ITEM, id("rock"));
        ROCK_ITEM = Registry.register(BuiltInRegistries.ITEM, item, new RockItem(new Item.Properties().setId(item).stacksTo(1).rarity(Rarity.RARE)));

        ResourceKey<Block> cake = ResourceKey.create(Registries.BLOCK, id("candly_cake"));
        CAKE = Registry.register(BuiltInRegistries.BLOCK, cake, new CakeBlock(BlockBehaviour.Properties.of().setId(cake).strength(0.5f).noOcclusion().lightLevel(s -> 3)));
        ResourceKey<Item> cakeItem = ResourceKey.create(Registries.ITEM, id("candly_cake"));
        CAKE_ITEM = Registry.register(BuiltInRegistries.ITEM, cakeItem, new BlockItem(CAKE, new Item.Properties().setId(cakeItem).useBlockDescriptionPrefix()));

        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(tab -> { tab.accept(ROCK_ITEM); tab.accept(CAKE_ITEM); });

        PayloadTypeRegistry.clientboundPlay().register(Kneel.TYPE, Kneel.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Lock.TYPE, Lock.CODEC);
        Story.init();
        ServerPlayNetworking.registerGlobalReceiver(Lock.TYPE, (payload, context) -> RockItem.lock(context.player()));

        // every dawn is his birthday, whether the sun did it or /time did
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            long time = Math.floorMod(server.overworld().getDefaultClockTime(), 24000L);
            boolean night = time >= 12500 && time < 23000;
            if (Boolean.TRUE.equals(wasNight) && !night) birthdayStart = server.overworld().getGameTime();
            wasNight = night;
        });
    }
}
