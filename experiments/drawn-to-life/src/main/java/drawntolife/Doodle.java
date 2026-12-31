package drawntolife;

import java.util.EnumSet;
import java.util.UUID;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** A creature somebody drew. It follows its artist; the main ink colour gives it a talent. */
public class Doodle extends PathfinderMob {
    private static final EntityDataAccessor<String> DRAWING = SynchedEntityData.defineId(Doodle.class, EntityDataSerializers.STRING);
    private String owner = "";

    public Doodle(EntityType<? extends Doodle> type, Level level) { super(type, level); }

    static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.ATTACK_DAMAGE, 5).add(Attributes.FOLLOW_RANGE, 24);
    }

    public String drawing() { return entityData.get(DRAWING); }

    private int ink() { return Drawing.decode(drawing()).mainColor(); }

    void bringToLife(Drawing drawing, Player artist) {
        entityData.set(DRAWING, drawing.encode());
        owner = artist.getUUID().toString();
        setPersistenceRequired();
        // red ink makes a fighter
        if (drawing.mainColor() == 1) getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(8);
    }

    public boolean ownedBy(Player player) { return owner.equals(player.getUUID().toString()); }

    private Player artist() {
        return owner.isEmpty() ? null : level().getPlayerByUUID(UUID.fromString(owner));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DRAWING, "");
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.25, true));
        goalSelector.addGoal(2, new FollowArtist());
        goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 8));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<Monster>(this, Monster.class, true) {
            @Override
            public boolean canUse() { return ink() == 1 && super.canUse(); }
        });
    }

    @Override
    public void aiStep() {
        super.aiStep();
        // green ink is bouncy
        if (!level().isClientSide() && onGround() && tickCount % 30 == 0 && ink() == 3) jumpFromGround();
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (player.isShiftKeyDown() && player.getItemInHand(hand).is(DrawnToLife.SKETCHBOOK) && ownedBy(player)) {
            if (!level().isClientSide()) discard();
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    @Override
    public boolean removeWhenFarAway(double distance) { return false; }

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        out.putString("Drawing", drawing());
        out.putString("Artist", owner);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        entityData.set(DRAWING, in.getStringOr("Drawing", ""));
        owner = in.getStringOr("Artist", "");
    }

    private class FollowArtist extends Goal {
        FollowArtist() { setFlags(EnumSet.of(Flag.MOVE)); }

        @Override
        public boolean canUse() {
            Player p = artist();
            return p != null && !p.isSpectator() && distanceToSqr(p) > 20;
        }

        @Override
        public void tick() {
            Player p = artist();
            if (p == null) return;
            if (distanceToSqr(p) > 400 && p.onGround()) setPos(p.getX(), p.getY(), p.getZ());
            else if (tickCount % 10 == 0) getNavigation().moveTo(p, 1.15);
        }
    }
}
