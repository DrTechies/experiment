package dev.gptid;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.phys.Vec3;

/**
 * The in-world ChatGPT companion. It is a persistent, non-physical,
 * non-damaging entity; its visual model is supplied by the client renderer.
 */
public final class ChatGptEntity extends Entity {
    public ChatGptEntity(EntityType<? extends ChatGptEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
        this.setCustomName(Component.literal("ChatGPT"));
        this.setCustomNameVisible(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        // No mutable synchronized fields are needed for the base companion.
    }

    @Override
    public void tick() {
        super.tick();
        // Keep the companion stationary while allowing normal entity lifecycle,
        // tracking, persistence and client-side rendering.
        this.setDeltaMovement(Vec3.ZERO);
        this.setNoGravity(true);
        this.noPhysics = true;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        // The entity currently has no additional per-instance state.
        this.setCustomName(Component.literal("ChatGPT"));
        this.setCustomNameVisible(true);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        // Name and visibility are reasserted on load to keep the identity fixed.
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return !this.isRemoved();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canBeCollidedWith(Entity other) {
        return false;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        if (!this.level().isClientSide()) {
            player.sendSystemMessage(Component.literal("[ChatGPT] Hello. I'm here."));
        }
        return InteractionResult.SUCCESS;
    }
}
