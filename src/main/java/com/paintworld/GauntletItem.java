package com.paintworld;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Hold right-click for one second to snap. Keep sneaking to reverse the snap. */
public class GauntletItem extends Item {
	public GauntletItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player user, InteractionHand hand) {
		user.startUsingItem(hand);
		return InteractionResult.CONSUME;
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity entity) {
		return 20;
	}

	@Override
	public ItemUseAnimation getUseAnimation(ItemStack stack) {
		return ItemUseAnimation.BOW;
	}

	@Override
	public void onUseTick(Level world, LivingEntity user, ItemStack stack, int remaining) {
		if (!(world instanceof ServerLevel level)) return;
		// six coloured stones of energy spiral into the hand
		Vec3 center = user.getEyePosition().add(user.getLookAngle().scale(1.6)).subtract(0, 0.3, 0);
		double r = 0.15 + remaining / 20.0;
		for (int i = 0; i < 6; i++) {
			double a = i * Math.PI / 3 + remaining * 0.4;
			Fx.particle(level, Colors.dust(i + 1, level.random, 0.6f), center.x + Math.cos(a) * r,
					center.y + Math.sin(a) * r * 0.6, center.z + Math.sin(a) * r, 1, 0, 0);
		}
		if (remaining % 5 == 0) {
			level.playSound(null, user.blockPosition(), SoundEvents.FIREWORK_ROCKET_TWINKLE, SoundSource.PLAYERS, 1,
					2 - remaining / 20f);
		}
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level world, LivingEntity user) {
		if (user instanceof ServerPlayer player) {
			Vec3 p = player.getEyePosition().add(player.getLookAngle().scale(1.6));
			Fx.particle(player.level(), ParticleTypes.END_ROD, p.x, p.y, p.z, 80, 0.1, 0.5);
			Snap.run(player, !player.isShiftKeyDown());
			player.getCooldowns().addCooldown(stack, 200);
		}
		return stack;
	}
}
