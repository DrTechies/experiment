package petrock;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: left click, stop counting the throw power. */
public record Lock() implements CustomPacketPayload {
    public static final Type<Lock> TYPE = new Type<>(PetRock.id("lock"));
    public static final StreamCodec<RegistryFriendlyByteBuf, Lock> CODEC = StreamCodec.unit(new Lock());
    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
