package dev.gptid;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.animation.object.PlayState;
import com.geckolib.util.GeckoLibUtil;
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

/** Stationary ChatGPT companion with synced GeckoLib idle, thinking, executing and hit animations. */
public final class ChatGptEntity extends PathfinderMob implements GeoEntity {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.chatgpt.idle");
    private static final RawAnimation THINKING = RawAnimation.begin().thenLoop("animation.chatgpt.thinking");
    private static final RawAnimation EXECUTING = RawAnimation.begin().thenLoop("animation.chatgpt.executing");
    private static final RawAnimation HURT = RawAnimation.begin().thenPlay("animation.chatgpt.hurt");

    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);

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

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<ChatGptEntity>("idle", 6,
            state -> state.setAndContinue(IDLE)));
        controllers.add(new AnimationController<ChatGptEntity>("actions", 3,
            state -> PlayState.STOP)
            .triggerableAnim("thinking", THINKING)
            .triggerableAnim("executing", EXECUTING)
            .triggerableAnim("hurt", HURT));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animationCache;
    }

    public void showThinkingAnimation() {
        if (!this.level().isClientSide()) triggerAnim("actions", "thinking");
    }

    public void showExecutingAnimation() {
        if (!this.level().isClientSide()) triggerAnim("actions", "executing");
    }

    public void clearActionAnimation() {
        if (!this.level().isClientSide()) stopTriggeredAnim("actions", null);
    }

    public static AttributeSupplier.Builder createAttributes() {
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
        triggerAnim("actions", "hurt");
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
