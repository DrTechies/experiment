package com.strawberry;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.WeakHashMap;

public final class StrawberryMod implements ModInitializer {
    public static final String MOD_ID = "strawberry";
    private static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    private static final Map<ServerLevel, Integer> CLOCK_PHASE = new WeakHashMap<>();

    @Override
    public void onInitialize() {
        // One in every 21 server ticks advances the in-game clock.
        // At 20 TPS this stretches a full day cycle from 20 minutes to about 7 hours.
        ServerTickEvents.END_LEVEL_TICK.register(level -> {
            int phase = (CLOCK_PHASE.getOrDefault(level, 0) + 1) % 21;
            CLOCK_PHASE.put(level, phase);
            if (phase != 0) {
                level.setDayTime(level.getDayTime() - 1L);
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
