package com.paintworld;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

public class PortalItem extends Item {
	public PortalItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		if (context.getPlayer() instanceof ServerPlayer player) {
			Shop.placePortal(player, context.getClickedPos().above());
		}
		return InteractionResult.SUCCESS;
	}
}
