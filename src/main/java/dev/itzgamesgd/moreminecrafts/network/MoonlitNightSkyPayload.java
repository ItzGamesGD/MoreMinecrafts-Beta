package dev.itzgamesgd.moreminecrafts.network;

import dev.itzgamesgd.moreminecrafts.core.ModIds;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Moonlit Afterglow 월야 강하 (T3 design §2.6): tells only the caster's client to show a night sky for
 * {@code durationTicks} (0 = end now). Purely visual; the server's day time is never touched.
 */
public record MoonlitNightSkyPayload(int durationTicks) implements CustomPacketPayload {
    public static final Type<MoonlitNightSkyPayload> TYPE = new Type<>(ModIds.id("moonlit_night_sky"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MoonlitNightSkyPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, MoonlitNightSkyPayload::durationTicks, MoonlitNightSkyPayload::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
