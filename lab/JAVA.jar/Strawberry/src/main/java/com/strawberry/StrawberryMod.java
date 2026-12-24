package com.strawberry;

import com.strawberry.entity.RoundlingEntity;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

public final class StrawberryMod implements ModInitializer {
    public static final String MOD_ID = "strawberry";
    public static final Identifier ROUNDLING_ID =
            Identifier.fromNamespaceAndPath(MOD_ID, "roundling");
    public static final ResourceKey<EntityType<?>> ROUNDLING_KEY =
            ResourceKey.create(Registries.ENTITY_TYPE, ROUNDLING_ID);
    public static final EntityType<RoundlingEntity> ROUNDLING = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            ROUNDLING_KEY,
            EntityType.Builder.of(RoundlingEntity::new, MobCategory.CREATURE)
                    .sized(0.78F, 1.36F)
                    .clientTrackingRange(10)
                    .build(ROUNDLING_KEY)
    );

    private static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    private static final Set<ServerLevel> CONFIGURED_CLOCKS =
            Collections.newSetFromMap(new WeakHashMap<>());

    @Override
    public void onInitialize() {
        FabricDefaultAttributeRegistry.register(ROUNDLING, RoundlingEntity.createAttributes());

        // Minecraft 26.3 exposes world time through ClockManager. A rate of 1/21
        // stretches the normal 20-minute day/night cycle to about seven hours.
        ServerTickEvents.START_LEVEL_TICK.register(level -> {
            if (CONFIGURED_CLOCKS.add(level)) {
                level.dimensionType().defaultClock().ifPresent(clock ->
                        level.clockManager().setRate(clock, 1.0f / 21.0f));
            }
        });

        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
            if (level instanceof ServerLevel serverLevel
                    && state.is(BlockTags.LOGS)
                    && !player.isCreative()) {
                TreePhysics.releaseConnectedTrunk(serverLevel, pos);
            }
        });

        LOGGER.info("Strawberry loaded: slow clock, falling trees and GeckoLib Roundling animations.");
    }
}
