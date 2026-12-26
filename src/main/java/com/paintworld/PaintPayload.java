package com.paintworld;

import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record PaintPayload(boolean reset, boolean all, List<Long> positions) implements CustomPacketPayload {
	public static final Type<PaintPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("paintworld", "paint"));
	public static final StreamCodec<RegistryFriendlyByteBuf, PaintPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, PaintPayload::reset,
			ByteBufCodecs.BOOL, PaintPayload::all,
			ByteBufCodecs.VAR_LONG.apply(ByteBufCodecs.list()), PaintPayload::positions,
			PaintPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
