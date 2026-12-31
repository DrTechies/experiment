package drawntolife;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client to server: "bring this sketch to life". */
public record DrawPayload(boolean bridge, String drawing) implements CustomPacketPayload {
    public static final Type<DrawPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("drawntolife", "draw"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DrawPayload> CODEC = StreamCodec.of(
            (buf, p) -> { buf.writeBoolean(p.bridge); buf.writeUtf(p.drawing, Drawing.MAX_LENGTH); },
            buf -> new DrawPayload(buf.readBoolean(), buf.readUtf(Drawing.MAX_LENGTH)));

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
