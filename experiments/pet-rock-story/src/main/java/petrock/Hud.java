package petrock;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** What the story wants on screen: the mission, what is being said, and whether a cutscene is running. */
public record Hud(String mission, String line, boolean cinema, int look) implements CustomPacketPayload {
    public static final Type<Hud> TYPE = new Type<>(PetRock.id("hud"));
    public static final StreamCodec<RegistryFriendlyByteBuf, Hud> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, Hud::mission, ByteBufCodecs.STRING_UTF8, Hud::line, ByteBufCodecs.BOOL, Hud::cinema, ByteBufCodecs.VAR_INT, Hud::look, Hud::new);
    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
