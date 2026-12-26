package com.strawberry;

import com.strawberry.entity.RoundlingEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(StrawberryMod.MOD_ID)
public final class StrawberryMod {
    public static final String MOD_ID = "strawberry";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, MOD_ID);
    public static final DeferredHolder<EntityType<?>, EntityType<RoundlingEntity>> ROUNDLING = ENTITY_TYPES.register("roundling", () -> EntityType.Builder.of(RoundlingEntity::new, MobCategory.CREATURE).sized(0.78F, 1.36F).clientTrackingRange(10).build("strawberry:roundling"));

    public StrawberryMod(IEventBus modBus) {
        ENTITY_TYPES.register(modBus);
        modBus.addListener(this::registerAttributes);
        NeoForge.EVENT_BUS.addListener(this::onBlockBreak);
        LOGGER.info("Strawberry Physics for NeoForge 1.21.1 loaded.");
    }

    private void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(ROUNDLING.get(), RoundlingEntity.createAttributes().build());
    }

    private void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.getLevel().isClientSide() || event.getPlayer().isCreative()) return;
        if (event.getState().is(net.minecraft.tags.BlockTags.LOGS) && event.getLevel() instanceof net.minecraft.server.level.ServerLevel level) {
            TreePhysics.releaseConnectedTrunk(level, event.getPos());
        }
    }
}
