package weatherdisasters;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public class WeatherDisasters implements ModInitializer {
    public static final SimpleParticleType FOG = FabricParticleTypes.simple(true);
    public static final SimpleParticleType HAIL = FabricParticleTypes.simple(true);

    @Override
    public void onInitialize() {
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, Identifier.fromNamespaceAndPath("weatherdisasters", "fog"), FOG);
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, Identifier.fromNamespaceAndPath("weatherdisasters", "hail"), HAIL);
        PayloadTypeRegistry.clientboundPlay().register(WeatherState.TYPE, WeatherState.CODEC);
        ServerTickEvents.END_SERVER_TICK.register(Storms::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> Storms.reset());

        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> {
            LiteralArgumentBuilder<CommandSourceStack> on = Commands.literal("true");
            LiteralArgumentBuilder<CommandSourceStack> off = Commands.literal("false");
            for (Disaster d : Disaster.values()) {
                on.then(Commands.literal(d.id).executes(c -> {
                    Storms.start(c.getSource(), d);
                    c.getSource().sendSuccess(() -> Component.literal("Disaster started: " + d.id), true);
                    return 1;
                }));
                off.then(Commands.literal(d.id).executes(c -> {
                    Storms.stop(c.getSource().getServer(), d);
                    c.getSource().sendSuccess(() -> Component.literal("Disaster stopped: " + d.id), true);
                    return 1;
                }));
            }
            off.then(Commands.literal("all").executes(c -> {
                for (Disaster d : Disaster.values()) Storms.stop(c.getSource().getServer(), d);
                c.getSource().sendSuccess(() -> Component.literal("All disasters stopped"), true);
                return 1;
            }));
            for (boolean value : new boolean[] {true, false}) {
                (value ? on : off).then(Commands.literal("natural").executes(c -> {
                    Storms.natural = value;
                    c.getSource().sendSuccess(() -> Component.literal("Random disasters: " + value), true);
                    return 1;
                }));
            }
            dispatcher.register(Commands.literal("disaster")
                    .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                    .then(on).then(off));
        });
    }
}
