package potato;

import io.netty.buffer.ByteBuf;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** One click is one punch. Power is 0.9 for a tap and up to 1.2 after holding for a second. */
public class Punch implements ModInitializer {
    public record Hit(long pos, int entity, float power) implements CustomPacketPayload {
        public static final Type<Hit> TYPE = new Type<>(Identifier.fromNamespaceAndPath("strawberry_mod", "punch"));
        public static final StreamCodec<ByteBuf, Hit> CODEC = StreamCodec.composite(
                ByteBufCodecs.LONG, Hit::pos, ByteBufCodecs.VAR_INT, Hit::entity, ByteBufCodecs.FLOAT, Hit::power, Hit::new);

        @Override
        public Type<Hit> type() {
            return TYPE;
        }
    }

    private record Spot(UUID player, BlockPos pos) {}

    private static final Identifier BOOST = Identifier.fromNamespaceAndPath("strawberry_mod", "punch_power");
    private static final Map<Spot, Float> damage = new HashMap<>();

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.serverboundPlay().register(Hit.TYPE, Hit.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Hit.TYPE, (hit, context) -> {
            ServerPlayer p = context.player();
            context.server().execute(() -> {
                float power = Math.max(0.9f, Math.min(1.2f, hit.power()));
                if (hit.entity() >= 0) entity(p, hit.entity(), power);
                else block(p, BlockPos.of(hit.pos()), power);
            });
        });
    }

    private static void entity(ServerPlayer p, int id, float power) {
        ServerLevel level = (ServerLevel) p.level();
        Entity target = level.getEntity(id);
        AttributeInstance strength = p.getAttribute(Attributes.ATTACK_DAMAGE);
        if (target == null || target == p || strength == null || p.distanceToSqr(target) > 36) return;
        strength.removeModifier(BOOST);
        strength.addTransientModifier(new AttributeModifier(BOOST, power - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        p.attack(target);
        strength.removeModifier(BOOST);
    }

    private static void block(ServerPlayer p, BlockPos pos, float power) {
        ServerLevel level = (ServerLevel) p.level();
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || p.isSpectator() || p.getEyePosition().distanceToSqr(Vec3.atCenterOf(pos)) > 42) return;
        AttackBlockCallback.EVENT.invoker().interact(p, level, InteractionHand.MAIN_HAND, pos, Direction.UP);

        float hardness = state.getDestroySpeed(level, pos);
        if (hardness < 0) return; // bedrock and friends
        float speed = Math.max(1, p.getMainHandItem().getDestroySpeed(state));
        boolean counted = state.is(BlockTags.LOGS) || state.getBlock().getDescriptionId().contains("glass");
        // trees and glass count punches themselves; everything else takes more punches the harder it is
        float need = counted ? 1 : Math.max(0.5f, hardness * 3 / speed);

        Spot spot = new Spot(p.getUUID(), pos.immutable());
        float total = damage.getOrDefault(spot, 0.1f) + power;
        level.playSound(null, pos, state.getSoundType().getHitSound(), SoundSource.BLOCKS, power, 0.8f);
        if (total >= need) {
            if (counted) damage.put(spot, total - 1);
            else {
                damage.remove(spot);
                level.destroyBlockProgress(p.getId(), pos, -1);
            }
            p.gameMode.destroyBlock(pos);
        } else {
            damage.put(spot, total);
            if (!counted) level.destroyBlockProgress(p.getId(), pos, (int) (total / need * 9));
        }
    }
}
