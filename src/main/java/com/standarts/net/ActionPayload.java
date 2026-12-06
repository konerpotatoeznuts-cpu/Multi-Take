package com.standarts.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client -> server: one input action. */
public record ActionPayload(int action, int arg) implements CustomPacketPayload {
    public static final int SUMMON = 0, RUSH = 1, LAUNCH = 2, SELECT_GAME = 3, JUMP_AIR = 4, SNEAK_AIR = 5,
            ATTACK = 6, DASH = 7, SKILL1 = 8, SKILL2 = 9, SKILL3 = 10, SKILL4 = 11, JUMP_GROUND = 12, ULT = 13, STAND_M1 = 14, ITEM_USE = 15, COIN = 16, CHARACTER = 17, BLOCK_ON = 18, BLOCK_OFF = 19;

    public static final Type<ActionPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("standarts", "action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ActionPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ActionPayload::action,
            ByteBufCodecs.VAR_INT, ActionPayload::arg,
            ActionPayload::new);

    @Override public Type<ActionPayload> type() { return TYPE; }
}
