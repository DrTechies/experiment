package com.strawberry;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

public final class StrawberryMod implements ModInitializer {
    public static final String MOD_ID = "strawberry";
    private static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    private static final Set<ServerLevel> CONFIGURED_CLOCKS =
            Collections.newSetFromMap(new WeakHashMap<>());

    @Override
    public void onInitialize() {
        // Minecraft 26.3 exposes world time through ClockManager. A rate of 1/21
        // stretches the normal 20-minute day/night cycle to about seven hours.
        ServerTickEvents.START_LEVEL_TICK.register(level -> {
            if (CONFIGURED_CLOCKS.add(level)) {
                level.dimensionType().defaultClock().ifPresent(clock ->
                        level.clockManager().setRate(clock, 1.0f / 21.0f));
            }
        });

        // When a trunk log is broken, release the connected trunk as falling blocks.
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
            if (level instanceof ServerLevel serverLevel
                    && state.is(BlockTags.LOGS)
                    && !player.isCreative()) {
                TreePhysics.releaseConnectedTrunk(serverLevel, pos);
            }
        });

        LOGGER.info("Strawberry Physics preview loaded. GeckoLib is required for the planned animation layer.");
    }
}
