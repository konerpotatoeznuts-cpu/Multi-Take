package com.standarts.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Server -> client: stand out?, active game mode, Saitama awakening + ultimate bar. */
public record SyncPayload(boolean summoned, int mode, boolean awakened, int ult) implements CustomPacketPayload {
    public static final Type<SyncPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("standarts", "sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SyncPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, SyncPayload::summoned,
            ByteBufCodecs.VAR_INT, SyncPayload::mode,
            ByteBufCodecs.BOOL, SyncPayload::awakened,
            ByteBufCodecs.VAR_INT, SyncPayload::ult,
            SyncPayload::new);

    @Override public Type<SyncPayload> type() { return TYPE; }
}
