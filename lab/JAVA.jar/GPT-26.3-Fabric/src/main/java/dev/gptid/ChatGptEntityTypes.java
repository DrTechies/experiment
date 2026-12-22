package dev.gptid;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** Summonable ChatGPT and invisible nothingness entities. */
public final class ChatGptEntityTypes {
    public static final ResourceKey<EntityType<?>> CHATGPT_KEY =
        ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath("gptid", "chatgpt"));
    public static final ResourceKey<EntityType<?>> NONE_KEY =
        ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath("gptid", "none"));

    public static final EntityType<ChatGptEntity> CHATGPT = Registry.register(
        BuiltInRegistries.ENTITY_TYPE, CHATGPT_KEY,
        EntityType.Builder.<ChatGptEntity>of(ChatGptEntity::new, MobCategory.MISC)
            .sized(0.6F, 1.8F).eyeHeight(1.62F).clientTrackingRange(8).updateInterval(2).build(CHATGPT_KEY));

    public static final EntityType<ChatGptEntity> NONE = Registry.register(
        BuiltInRegistries.ENTITY_TYPE, NONE_KEY,
        EntityType.Builder.<ChatGptEntity>of(ChatGptEntity::new, MobCategory.MISC)
            .sized(0.1F, 0.1F).clientTrackingRange(8).updateInterval(2).build(NONE_KEY));

    private ChatGptEntityTypes() {}
    public static void register() { /* force class initialization and registry insertion */ }
}
