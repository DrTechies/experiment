package drawntolife;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;

public class DrawnToLife implements ModInitializer {
    public static EntityType<Doodle> DOODLE;
    public static Item SKETCHBOOK;

    static Identifier id(String path) { return Identifier.fromNamespaceAndPath("drawntolife", path); }

    @Override
    public void onInitialize() {
        ResourceKey<EntityType<?>> doodle = ResourceKey.create(Registries.ENTITY_TYPE, id("doodle"));
        DOODLE = Registry.register(BuiltInRegistries.ENTITY_TYPE, doodle,
                EntityType.Builder.of(Doodle::new, MobCategory.CREATURE).sized(0.9f, 1.6f).clientTrackingRange(10).build(doodle));
        FabricDefaultAttributeRegistry.register(DOODLE, Doodle.attributes());

        ResourceKey<Item> book = ResourceKey.create(Registries.ITEM, id("sketchbook"));
        SKETCHBOOK = Registry.register(BuiltInRegistries.ITEM, book, new SketchbookItem(new Item.Properties().setId(book).stacksTo(1)));
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(tab -> tab.accept(SKETCHBOOK));

        PayloadTypeRegistry.serverboundPlay().register(DrawPayload.TYPE, DrawPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(DrawPayload.TYPE, (payload, context) -> Conjure.run(context.player(), payload));
    }
}
