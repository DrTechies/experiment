package petrock;

import com.geckolib.animatable.GeoItem;
import com.geckolib.animatable.client.GeoRenderProvider;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.util.GeckoLibUtil;
import java.util.HashMap;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** "Rock". Tap: put him down. Hold 1s: charge, +10% every 0.1s. Left click: stop counting. Let go: throw. */
public class RockItem extends Item implements GeoItem {
    private static final int USE = 72000, CHARGE_AFTER = 20;
    private static final HashMap<UUID, Integer> LOCKED = new HashMap<>();
    private static final HashMap<UUID, Integer> HELD = new HashMap<>();
    /** filled in by the client */
    public static Object renderProvider;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public RockItem(Properties properties) { super(properties); }

    private static int power(int held) { return Math.clamp((held - CHARGE_AFTER) / 2 * 10, 0, 100); }

    static void lock(ServerPlayer player) {
        Integer held = HELD.get(player.getUUID());
        if (player.isUsingItem() && held != null && held >= CHARGE_AFTER) LOCKED.putIfAbsent(player.getUUID(), power(held));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        LOCKED.remove(player.getUUID());
        HELD.remove(player.getUUID());
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) { return USE; }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) { return ItemUseAnimation.NONE; }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        if (!(user instanceof ServerPlayer player)) return;
        int held = USE - remaining;
        HELD.put(player.getUUID(), held);
        if (held < CHARGE_AFTER) return;
        Integer locked = LOCKED.get(player.getUUID());
        player.sendOverlayMessage(Component.literal(locked == null ? "Throw " + power(held) + "%" : "Throw " + locked + "% (locked)"));
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity user, int remaining) {
        if (!(level instanceof ServerLevel server) || !(user instanceof ServerPlayer player)) return false;
        int held = USE - remaining;
        Integer locked = LOCKED.remove(player.getUUID());
        HELD.remove(player.getUUID());
        Rock rock = PetRock.ROCK.create(server, net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
        if (rock == null) return false;
        rock.setOwner(player);
        if (player.isInWaterOrRain()) rock.soak();
        // face whoever let go of him
        float yaw = player.getYRot() + 180;
        rock.setYRot(yaw);
        rock.setYHeadRot(yaw);
        rock.setYBodyRot(yaw);
        Vec3 look = player.getLookAngle();
        if (held < CHARGE_AFTER) {
            Vec3 flat = look.multiply(1, 0, 1).normalize();
            Vec3 at = player.position().add(flat.scale(1.5));
            if (!server.noCollision(rock.getType().getDimensions().makeBoundingBox(at))) at = player.position();
            rock.setPos(at.x, at.y, at.z);
            server.addFreshEntity(rock);
        } else {
            int power = locked != null ? locked : power(held);
            rock.setPos(player.getX() + look.x * 0.6, player.getEyeY() - 0.3, player.getZ() + look.z * 0.6);
            rock.setDeltaMovement(look.scale(0.25 + 1.75 * power / 100.0));
            server.addFreshEntity(rock);
            server.playSound(null, player.blockPosition(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 1f, 0.5f);
        }
        player.setItemInHand(player.getUsedItemHand(), ItemStack.EMPTY);
        // every throw costs one hidden heart
        if (held >= CHARGE_AFTER) rock.drain(2);
        return true;
    }

    @Override
    public void createGeoRenderer(Consumer<GeoRenderProvider> consumer) {
        if (renderProvider != null) consumer.accept((GeoRenderProvider) renderProvider);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {}

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
