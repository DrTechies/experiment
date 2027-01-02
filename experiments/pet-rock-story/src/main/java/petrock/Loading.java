package petrock;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record Loading(int which) implements CustomPacketPayload {
    public static final Type<Loading> TYPE = new Type<>(PetRock.id("loading"));
    public static final StreamCodec<RegistryFriendlyByteBuf, Loading> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Loading::which, Loading::new);
    public static final int TICKS = 280;
    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
