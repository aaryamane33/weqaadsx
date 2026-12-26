package com.paintworld;

import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Hold right-click to spray. Sneak + right-click changes colour. */
public class WaterGunItem extends Item {
	private static final double REACH = 5;

	public WaterGunItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player user, InteractionHand hand) {
		if (user.isShiftKeyDown()) {
			if (user instanceof ServerPlayer player) Colors.next(player);
			return InteractionResult.SUCCESS;
		}
		user.startUsingItem(hand);
		return InteractionResult.CONSUME;
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity entity) {
		return 72000;
	}

	@Override
	public ItemUseAnimation getUseAnimation(ItemStack stack) {
		return ItemUseAnimation.NONE;
	}

	@Override
	public void onUseTick(Level world, LivingEntity user, ItemStack stack, int remaining) {
		if (!(user instanceof ServerPlayer player) || !(world instanceof ServerLevel level)) return;
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getLookAngle();
		BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(look.scale(REACH)),
				ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
		Vec3 end = hit.getLocation();
		Vec3 side = look.cross(new Vec3(0, 1, 0)).normalize().scale(0.3);
		Vec3 muzzle = eye.add(look.scale(0.9)).add(side).subtract(0, 0.25, 0);
		int mode = Colors.mode(player);
		for (int i = 0; i < 12; i++) {
			// the stream moves forward and sags a little, like real water
			double t = (i + (remaining % 3 == 0 ? 0 : remaining % 3 == 2 ? 0.33 : 0.66)) / 12.0;
			Vec3 p = muzzle.lerp(end, t).subtract(0, Math.sin(t * Math.PI) * 0.12, 0);
			Fx.particle(level, Colors.dust(mode, level.random, 0.7f), p.x, p.y, p.z, 1, 0.03, 0);
		}
		if (remaining % 2 == 0) {
			Fx.particle(level, ParticleTypes.SPLASH, end.x, end.y, end.z, 14, 0.5, 0.1);
			Fx.particle(level, Colors.dust(mode, level.random, 1.2f), end.x, end.y, end.z, 6, 0.6, 0);
			if (hit.getType() == HitResult.Type.BLOCK) {
				BlockPos center = hit.getBlockPos();
				PaintWorld.paintMany(player, Fx.ball(center, 1), true);
			}
		}
		if (remaining % 4 == 0) {
			level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_SPLASH, SoundSource.PLAYERS, 0.25f, 1.8f);
		}
	}
}
