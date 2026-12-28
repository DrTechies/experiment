package com.strawberry;

import com.strawberry.entity.RoundlingEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

@Mod(StrawberryMod.MOD_ID)
public final class StrawberryMod {
    public static final String MOD_ID = "strawberry";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, MOD_ID);
    public static final DeferredHolder<EntityType<?>, EntityType<RoundlingEntity>> ROUNDLING =
            ENTITY_TYPES.register("roundling", () -> EntityType.Builder
                    .of(RoundlingEntity::new, MobCategory.CREATURE)
                    .sized(0.78F, 1.36F)
                    .clientTrackingRange(10)
                    .build("strawberry:roundling"));

    private static final Set<net.minecraft.server.level.ServerLevel> SLOWED_LEVELS =
            Collections.newSetFromMap(new WeakHashMap<>());

    public StrawberryMod(IEventBus modBus) {
        ENTITY_TYPES.register(modBus);
        modBus.addListener(this::registerAttributes);
        NeoForge.EVENT_BUS.addListener(this::onBlockBreak);
        NeoForge.EVENT_BUS.addListener(this::onLevelTick);
        NeoForge.EVENT_BUS.addListener(PunchPhysics::onLeftClickBlock);
        NeoForge.EVENT_BUS.addListener(ItemWeight::onItemTooltip);
        LOGGER.info("Strawberry Physics 2.6.0 port for NeoForge 1.21.1 loaded.");
    }

    private void registerAttributes(net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent event) {
        event.put(ROUNDLING.get(), RoundlingEntity.createAttributes().build());
    }

    private void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.getLevel().isClientSide() || event.getPlayer().isCreative()) return;
        if (event.getState().is(net.minecraft.tags.BlockTags.LOGS)
                && event.getLevel() instanceof net.minecraft.server.level.ServerLevel level
                && event.getPlayer() instanceof net.minecraft.server.level.ServerPlayer player) {
            TreePhysics.releaseConnectedTrunk(level, event.getPos(), player);
        }
    }

    private void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof net.minecraft.server.level.ServerLevel level)) return;
        if (SLOWED_LEVELS.add(level)) {
            level.setDayTimePerTick(1.0F / 21.0F);
        }
        if (level.dimension() == Level.OVERWORLD && level.getServer().getTickCount() % 10 == 0) {
            for (net.minecraft.server.level.ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
                ItemWeight.update(player);
            }
        }
    }
}