package dev.itzgamesgd.moreminecrafts.network;

import dev.itzgamesgd.moreminecrafts.core.ModIds;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Frozen Sword F Absolute Zero (T3 design §2.7): tells only the caster's client about their active glacier domain
 * bounds so client-side movement applies the same ice-friction immunity as the server.
 */
public record FrostDomainClientPayload(boolean active, int cx, int cy, int cz, int radius) implements CustomPacketPayload {
    public static final Type<FrostDomainClientPayload> TYPE = new Type<>(ModIds.id("frost_domain_client"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FrostDomainClientPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, FrostDomainClientPayload::active,
            ByteBufCodecs.VAR_INT, FrostDomainClientPayload::cx,
            ByteBufCodecs.VAR_INT, FrostDomainClientPayload::cy,
            ByteBufCodecs.VAR_INT, FrostDomainClientPayload::cz,
            ByteBufCodecs.VAR_INT, FrostDomainClientPayload::radius,
            FrostDomainClientPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
