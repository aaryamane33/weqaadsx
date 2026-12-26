package com.paintworld;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Screen flash, plus the spreading colour wave when wave is true. */
public record EffectPayload(long center, boolean toColor, boolean wave) implements CustomPacketPayload {
	public static final Type<EffectPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("paintworld", "effect"));
	public static final StreamCodec<RegistryFriendlyByteBuf, EffectPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_LONG, EffectPayload::center,
			ByteBufCodecs.BOOL, EffectPayload::toColor,
			ByteBufCodecs.BOOL, EffectPayload::wave,
			EffectPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
