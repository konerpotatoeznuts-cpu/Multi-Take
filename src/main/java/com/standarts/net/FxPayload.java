package com.standarts.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Server -> client screen effects. kind: 1 Death Counter cutscene, 2 Omni-Directional cutscene, 3 screen shake (arg = strength), 4 white flash. */
public record FxPayload(int kind, int arg) implements CustomPacketPayload {
    public static final Type<FxPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("standarts", "fx"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FxPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, FxPayload::kind,
            ByteBufCodecs.VAR_INT, FxPayload::arg,
            FxPayload::new);

    @Override public Type<FxPayload> type() { return TYPE; }
}
