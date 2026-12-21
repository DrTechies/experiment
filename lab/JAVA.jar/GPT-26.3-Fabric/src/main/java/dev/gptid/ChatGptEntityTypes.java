package dev.gptid;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** Registration for the persistent ChatGPT companion entity. */
public final class ChatGptEntityTypes {
    public static final ResourceKey<EntityType<?>> CHATGPT_KEY =
        ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath("gptid", "chatgpt"));

    public static final EntityType<ChatGptEntity> CHATGPT = Registry.register(
        BuiltInRegistries.ENTITY_TYPE,
        CHATGPT_KEY,
        EntityType.Builder.<ChatGptEntity>of(ChatGptEntity::new, MobCategory.MISC)
            .sized(0.78F, 1.95F)
            .eyeHeight(1.78F)
            .clientTrackingRange(8)
            .updateInterval(2)
            .build(CHATGPT_KEY)
    );

    private ChatGptEntityTypes() {}

    public static void register() {
        // Calling this method forces class initialization and registry insertion.
    }
}
