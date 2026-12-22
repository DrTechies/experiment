package dev.gptid;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.player.Player;
import java.util.Comparator;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * ChatGPT uses Minecraft's normal living-mob lifecycle and player-like proportions.
 * Its client renderer uses the vanilla wide Steve model with a custom 64x64 skin.
 */
public final class ChatGptEntity extends PathfinderMob {
    public ChatGptEntity(EntityType<? extends ChatGptEntity> type, Level level) {
        super(type, level);
        this.setNoAi(true);
        this.setNoGravity(true);
        this.noPhysics = true;
        boolean nothingness = type == ChatGptEntityTypes.NONE;
        this.setCustomName(nothingness ? null : Component.literal("ChatGPT"));
        this.setCustomNameVisible(!nothingness);
        if (nothingness) this.setInvisible(true);
        this.setPersistenceRequired();
    }

    /** Living-mob attributes are mandatory for safe entity construction and spawning. */
    public static AttributeSupplier.Builder createAttributes() {
        // Mob.createMobAttributes() already contains the complete standard living-mob attributes.
        return Mob.createMobAttributes();
    }

    @Override
    protected void registerGoals() {
        // Intentionally stationary: no wandering, combat, or target goals.
    }

    @Override
    public void tick() {
        super.tick();
        this.setDeltaMovement(Vec3.ZERO);
        this.setNoGravity(true);
        this.noPhysics = true;

        Player nearest = this.level().getEntitiesOfClass(Player.class,
                this.getBoundingBox().inflate(16.0),
                player -> player.isAlive() && !player.isSpectator())
            .stream()
            .min(Comparator.comparingDouble(this::distanceToSqr))
            .orElse(null);
        if (nearest != null) {
            double dx = nearest.getX() - this.getX();
            double dz = nearest.getZ() - this.getZ();
            float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
            this.setYRot(yaw);
            this.setYHeadRot(yaw);
            this.setYBodyRot(yaw);
        }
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
            player.sendSystemMessage(Component.literal(
                "[ChatGPT] I'm ready. Send normal chat within 16 blocks, or use /gptid ask <message>."));
        }
        return InteractionResult.SUCCESS;
    }
}
