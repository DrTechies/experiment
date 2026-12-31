package weatherdisasters;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** What the server tells each client: which disasters are on, how high the water is, where the tornado is. */
public record WeatherState(int active, float floodY, double tx, double ty, double tz) implements CustomPacketPayload {
    public static final Type<WeatherState> TYPE = new Type<>(Identifier.fromNamespaceAndPath("weatherdisasters", "state"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WeatherState> CODEC = StreamCodec.of(
            (buf, s) -> { buf.writeInt(s.active); buf.writeFloat(s.floodY); buf.writeDouble(s.tx); buf.writeDouble(s.ty); buf.writeDouble(s.tz); },
            buf -> new WeatherState(buf.readInt(), buf.readFloat(), buf.readDouble(), buf.readDouble(), buf.readDouble()));
    public static final WeatherState CALM = new WeatherState(0, Float.NaN, 0, 0, 0);

    public boolean on(Disaster d) { return (active & d.bit()) != 0; }
    public boolean flooded() { return !Float.isNaN(floodY); }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
