package petrock;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.util.GeckoLibUtil;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** He has no goals at all: he never moves unless the world moves him. */
public class Rock extends Mob implements GeoEntity {
    public static final int FALL_TICKS = 60, BIRTHDAY_TICKS = 1200;
    private static final EntityDataAccessor<Integer> BIRTHDAY = SynchedEntityData.defineId(Rock.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> WET = SynchedEntityData.defineId(Rock.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(Rock.class, EntityDataSerializers.INT);
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private String owner = "";
    private int safeUntil, wetTicks, pickTicks, awayTicks, awayNeeded;
    private UUID picker;

    public Rock(EntityType<? extends Rock> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, 60).add(Attributes.MOVEMENT_SPEED, 0).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    /** ticks into the birthday, or -1 */
    public int birthday() { return entityData.get(BIRTHDAY); }
    public int look() { return entityData.get(LOOK); }
    public boolean wet() { return entityData.get(WET); }
    void soak() { wetTicks = 600; }
    void setOwner(Player p) { owner = p.getUUID().toString(); }

    private ServerPlayer ownerPlayer() {
        if (owner.isEmpty() || !(level() instanceof ServerLevel server)) return null;
        return server.getServer().getPlayerList().getPlayer(UUID.fromString(owner));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(BIRTHDAY, -1);
        builder.define(WET, false);
        builder.define(LOOK, 0);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level) || !isAlive()) return;
        long since = level.getGameTime() - PetRock.birthdayStart;
        int party = since >= 0 && since < BIRTHDAY_TICKS && !Story.in(level) ? (int) since : -1;
        entityData.set(BIRTHDAY, party);
        entityData.set(LOOK, Story.in(level) ? Story.look() : 0);
        if (party >= 0) {
            setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0);
            if (party == FALL_TICKS) sound(level, SoundEvents.NOTE_BLOCK_CHIME.value());
        }
        if (isInWaterOrRain() || getY() < floodHeight()) soak();
        if (wetTicks > 0) {
            wetTicks--;
            if (tickCount % 8 == 0) level.sendParticles(ParticleTypes.DRIPPING_WATER, getX(), getY() + 0.5, getZ(), 1, 0.25, 0.1, 0.25, 0);
        }
        entityData.set(WET, wetTicks > 0);
        pickingUp(level);
        cake(level, party);
    }

    /** the Weather Disasters flood is not real water, so ask that mod how high it is */
    private static double floodHeight() {
        if (!FabricLoader.getInstance().isModLoaded("weatherdisasters")) return -1e9;
        try {
            float y = Class.forName("weatherdisasters.Storms").getField("floodY").getFloat(null);
            return Float.isNaN(y) ? -1e9 : y;
        } catch (ReflectiveOperationException e) {
            return -1e9;
        }
    }

    private void sound(ServerLevel level, net.minecraft.sounds.SoundEvent sound) {
        level.playSound(null, blockPosition(), sound, SoundSource.NEUTRAL, 1f, 1f);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        if (!owner.isEmpty() && !owner.equals(player.getUUID().toString())) return InteractionResult.PASS;
        // nobody grabs him while the hat is on its way down
        if (birthday() >= 0 && birthday() < FALL_TICKS) return InteractionResult.FAIL;
        if (player instanceof ServerPlayer server && pickTicks == 0) {
            picker = player.getUUID();
            pickTicks = 1;
            ServerPlayNetworking.send(server, new Kneel());
        }
        return InteractionResult.SUCCESS;
    }

    /** one second: down on one knee, then he is in your hand, then up again */
    private void pickingUp(ServerLevel level) {
        if (pickTicks == 0) return;
        Player player = level.getPlayerByUUID(picker);
        if (player == null || distanceToSqr(player) > 30 || !player.getMainHandItem().isEmpty()) { pickTicks = 0; return; }
        if (++pickTicks < 20) return;
        ItemStack stack = new ItemStack(PetRock.ROCK_ITEM);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.getCooldowns().addCooldown(stack, 20);
        discard();
    }

    /** Candly cake next to him, you 6 blocks away with your back turned for 3 to 4 seconds: gone. */
    private void cake(ServerLevel level, int party) {
        ServerPlayer player = ownerPlayer();
        if (party < 0 || player == null) { awayTicks = 0; return; }
        BlockPos cake = null;
        for (BlockPos pos : BlockPos.betweenClosed(blockPosition().offset(-2, -1, -2), blockPosition().offset(2, 1, 2)))
            if (level.getBlockState(pos).is(PetRock.CAKE)) { cake = pos.immutable(); break; }
        Vec3 to = position().subtract(player.position()).multiply(1, 0, 1);
        Vec3 look = player.getLookAngle().multiply(1, 0, 1).normalize();
        if (cake == null || to.length() < 6 || look.dot(to.normalize()) > -0.3) { awayTicks = 0; return; }
        if (awayTicks == 0) awayNeeded = 60 + random.nextInt(21);
        if (++awayTicks < awayNeeded) return;
        level.removeBlock(cake, false);
        level.sendParticles(ParticleTypes.HEART, getX(), getY() + 1, getZ(), 5, 0.3, 0.2, 0.3, 0);
        sound(level, SoundEvents.PLAYER_BURP);
        awayTicks = 0;
    }

    /** Anything that hurts him comes out of the hidden hearts. Punches and landings do not. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.is(DamageTypes.GENERIC_KILL)) { drain(Integer.MAX_VALUE / 2); return true; }
        if (source.getEntity() instanceof Player || source.is(DamageTypes.FALL) || source.is(DamageTypes.IN_WALL) || tickCount < safeUntil) return false;
        safeUntil = tickCount + 10;
        if (source.is(DamageTypes.DROWN)) soak();
        drain(Math.max(1, Math.round(amount)));
        return true;
    }

    /** if he dies, you die with him */
    void drain(int amount) {
        if (level() instanceof ServerLevel s && Story.in(s)) return; // nobody dies in the story
        ServerPlayer player = ownerPlayer();
        if (player == null) return;
        int left = Math.max(0, PetRock.hearts(player) - amount);
        player.setAttached(PetRock.HEARTS, left);
        if (left > 0 || !(level() instanceof ServerLevel level)) return;
        level.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.4, getZ(), 30, 0.3, 0.3, 0.3, 0.02);
        discard();
        player.hurtServer((ServerLevel) player.level(), player.damageSources().genericKill(), Float.MAX_VALUE);
    }

    @Override
    public boolean isPushable() { return false; }

    @Override
    public boolean removeWhenFarAway(double distance) { return false; }

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        out.putString("Owner", owner);
        out.putInt("Wet", wetTicks);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        owner = in.getStringOr("Owner", "");
        wetTicks = in.getIntOr("Wet", 0);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {}

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
