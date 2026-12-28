package com.strawberry;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Strawberry's current clock: 4 real hours of daylight and 3 real hours of night.
 * Vanilla time progression is paused, then advanced at a different tick interval
 * depending on whether the overworld is in its day or night half.
 */
final class SlowDayClock {
    private static final Map<ServerLevel, State> STATES = new WeakHashMap<>();

    private static final class State {
        long ticks;
        int gameTime;
    }

    private SlowDayClock() {}

    static void tick(ServerLevel level) {
        if (level.dimension() != Level.OVERWORLD) return;

        State state = STATES.get(level);
        if (state == null) {
            level.setDayTimePerTick(0.0F);
            state = new State();
            state.gameTime = (int) Math.floorMod(level.getDayTime(), 24000L);
            STATES.put(level, state);
        }

        // 12000 daylight steps over 4 hours: 24 server ticks per game-time step.
        // 12000 night steps over 3 hours: 18 server ticks per game-time step.
        int interval = state.gameTime < 12000 ? 24 : 18;
        if (++state.ticks < interval) return;

        state.ticks = 0;
        state.gameTime = (state.gameTime + 1) % 24000;
        level.setDayTime(level.getDayTime() + 1L);
    }
}