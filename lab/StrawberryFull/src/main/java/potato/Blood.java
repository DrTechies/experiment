package potato;

import io.netty.buffer.ByteBuf;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Tells nearby clients to spray blood from a point. */
public class Blood implements ModInitializer {
    public record Spray(double x, double y, double z, int amount, float dx, float dz)
            implements CustomPacketPayload {
        public static final Type<Spray> TYPE = new Type<>(Identifier.fromNamespaceAndPath("strawberry_mod", "blood"));
        public static final StreamCodec<ByteBuf, Spray> CODEC = StreamCodec.composite(
                ByteBufCodecs.DOUBLE, Spray::x, ByteBufCodecs.DOUBLE, Spray::y, ByteBufCodecs.DOUBLE, Spray::z,
                ByteBufCodecs.VAR_INT, Spray::amount, ByteBufCodecs.FLOAT, Spray::dx, ByteBufCodecs.FLOAT, Spray::dz,
                Spray::new);

        @Override
        public Type<Spray> type() {
            return TYPE;
        }
    }

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.clientboundPlay().register(Spray.TYPE, Spray.CODEC);
    }

    /** dx, dz: the way the wound faces; zero sprays all round. */
    public static void spray(ServerLevel level, double x, double y, double z, int amount, float dx, float dz) {
        for (ServerPlayer viewer : level.players())
            if (viewer.distanceToSqr(x, y, z) < 48 * 48)
                ServerPlayNetworking.send(viewer, new Spray(x, y, z, amount, dx, dz));
    }
}
