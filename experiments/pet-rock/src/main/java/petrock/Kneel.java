package petrock;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to client: get down and pick him up. */
public record Kneel() implements CustomPacketPayload {
    public static final Type<Kneel> TYPE = new Type<>(PetRock.id("kneel"));
    public static final StreamCodec<RegistryFriendlyByteBuf, Kneel> CODEC = StreamCodec.unit(new Kneel());
    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
