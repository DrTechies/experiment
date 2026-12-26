package potato;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;

/** 4 real hours of daylight, 3 real hours of night. */
public class SlowDay implements ModInitializer {
    private long ticks;     // server ticks since the last clock step
    private int gameTime;   // 0..23999, 0 = morning

    @Override
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            run(server, "time of minecraft:overworld set day");
            run(server, "time of minecraft:overworld pause");
            gameTime = 1000; // the "day" marker
            ticks = 0;
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            // day: 12000 steps in 4 h = every 24 ticks; night: 12000 steps in 3 h = every 18
            if (++ticks < (gameTime < 12000 ? 24 : 18)) return;
            ticks = 0;
            gameTime = (gameTime + 1) % 24000;
            run(server, "time of minecraft:overworld add 1");
        });
    }

    private static void run(MinecraftServer server, String command) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command);
    }
}
