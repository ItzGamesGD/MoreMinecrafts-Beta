package dev.itzgamesgd.moreminecrafts.network;

import dev.itzgamesgd.moreminecrafts.core.ModIds;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Poseidon Spear right-click re-input flight (T3 design §2.2): tells the caster and nearby clients to render the
 * flying player in a slightly forward-leaning pose instead of vanilla Riptide's body spin. Purely visual.
 */
public record PoseidonFlightPosePayload(int entityId, boolean flying) implements CustomPacketPayload {
    public static final Type<PoseidonFlightPosePayload> TYPE = new Type<>(ModIds.id("poseidon_flight_pose"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PoseidonFlightPosePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PoseidonFlightPosePayload::entityId,
            ByteBufCodecs.BOOL, PoseidonFlightPosePayload::flying,
            PoseidonFlightPosePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
