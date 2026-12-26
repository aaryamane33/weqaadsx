package com.paintworld;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class Shots {
	private record Shot(ItemEntity entity, ServerPlayer owner) {}

	private static final List<Shot> FLYING = new ArrayList<>();

	public static void fire(ServerPlayer player) {
		ServerLevel level = player.level();
		Vec3 look = player.getLookAngle();
		Vec3 start = player.getEyePosition().add(look.scale(0.6)).subtract(0, 0.25, 0);
		ItemEntity entity = new ItemEntity(level, start.x, start.y, start.z, new ItemStack(PaintWorld.balloon),
				look.x, look.y, look.z);
		entity.setNeverPickUp();
		level.addFreshEntity(entity);
		FLYING.add(new Shot(entity, player));
		level.playSound(null, player.blockPosition(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 1, 1);
	}

	public static void init() {
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> FLYING.clear());
		ServerTickEvents.END_SERVER_TICK.register(server -> FLYING.removeIf(shot -> {
			ItemEntity e = shot.entity();
			if (e.isRemoved()) return true;
			ServerLevel level = (ServerLevel) e.level();
			Vec3 from = e.position();
			BlockHitResult hit = level.clip(new ClipContext(from, from.add(e.getDeltaMovement()),
					ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, e));
			boolean blocked = hit.getType() == HitResult.Type.BLOCK;
			Fx.particle(level, Colors.dust(1, level.random, 1), from.x, from.y + 0.2, from.z, 2, 0.05, 0);
			if (!blocked && !e.onGround() && !e.horizontalCollision && !e.verticalCollision && e.tickCount < 60) return false;
			splash(shot, level, blocked ? hit.getBlockPos() : e.blockPosition());
			e.discard();
			return true;
		}));
	}

	private static void splash(Shot shot, ServerLevel level, BlockPos center) {
		double x = center.getX() + 0.5, y = center.getY() + 1, z = center.getZ() + 0.5;
		Fx.particle(level, ParticleTypes.SPLASH, x, y, z, 120, 1.2, 0.2);
		for (int i = 0; i < 40; i++) {
			Fx.particle(level, Colors.dust(0, level.random, 1.5f), x, y, z, 2, 1.5, 0);
		}
		level.playSound(null, center, SoundEvents.PLAYER_SPLASH, SoundSource.PLAYERS, 1, 1);
		PaintWorld.paintMany(shot.owner(), Fx.ball(center, 3), true);
	}
}
