package com.paintworld;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Rotations;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Aim at a spot: warning ring, falling meteor, blast, colour shockwave and fragments. */
public class MeteorItem extends Item {
	private static final int BLAST = 40;
	private static final int APPEAR = 20;
	private static final int IMPACT = 80;
	private static final float SIZE = 6;

	public MeteorItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player user, InteractionHand hand) {
		if (user instanceof ServerPlayer player) {
			HitResult hit = player.pick(64, 0, false);
			if (hit.getType() != HitResult.Type.BLOCK) {
				player.displayClientMessage(Component.literal("Aim at a block to call the meteor"), true);
				return InteractionResult.FAIL;
			}
			Fx.add(new Meteor(player, hit.getLocation()));
			player.getCooldowns().addCooldown(player.getItemInHand(hand), 1200);
		}
		return InteractionResult.SUCCESS;
	}

	private static class Meteor implements Fx.Task {
		private final ServerPlayer player;
		private final ServerLevel level;
		private final Vec3 target, from;
		private final List<double[]> pieces = new ArrayList<>(); // x y z vx vy vz
		private final Set<Long> done = new HashSet<>();
		private ArmorStand rock;
		private int age;

		Meteor(ServerPlayer player, Vec3 target) {
			this.player = player;
			this.level = player.level();
			this.target = target;
			double yaw = Math.toRadians(player.getYRot());
			// comes from behind the player, high up
			this.from = target.add(Math.sin(yaw) * 30, 50, -Math.cos(yaw) * 30);
			level.setWeatherParameters(0, 200, true, true);
			level.playSound(null, BlockPos.containing(target), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 3, 0.5f);
		}

		@Override
		public boolean tick() {
			age++;
			if (age < IMPACT) {
				if (age % 4 == 0) warning();
				if (age >= APPEAR) fall();
				return false;
			}
			if (age == IMPACT) impact();
			int r = age - IMPACT;
			if (r <= BLAST) shockwave(r);
			fragments();
			if (r > BLAST && pieces.isEmpty()) {
				level.setWeatherParameters(6000, 0, false, false);
				return true;
			}
			return false;
		}

		private void warning() {
			double pulse = 6 + 2 * Math.sin(age * 0.3);
			for (int i = 0; i < 40; i++) {
				double a = i * Math.PI / 20 + age * 0.05;
				Fx.particle(level, Colors.dust(1, level.random, 2), target.x + Math.cos(a) * pulse, target.y + 0.3,
						target.z + Math.sin(a) * pulse, 1, 0, 0);
			}
		}

		private void fall() {
			double t = (age - APPEAR) / (double) (IMPACT - APPEAR);
			Vec3 p = from.lerp(target, t * t); // speeds up as it falls
			if (rock == null) {
				rock = new ArmorStand(level, p.x, p.y, p.z);
				rock.setInvisible(true);
				rock.setNoGravity(true);
				rock.addTag("paintfx");
				rock.getAttribute(Attributes.SCALE).setBaseValue(SIZE);
				rock.setItemSlot(EquipmentSlot.HEAD, new ItemStack(PaintWorld.meteorRock));
				level.addFreshEntity(rock);
			}
			// the head sits about 1.7 blocks above the feet, times the scale
			rock.teleportTo(p.x, p.y - 1.7 * SIZE, p.z);
			rock.setHeadPose(new Rotations(age * 9, age * 13, 0));
			Fx.particle(level, ParticleTypes.FLAME, p.x, p.y, p.z, 40, 1.4, 0.05);
			Fx.particle(level, ParticleTypes.LARGE_SMOKE, p.x, p.y, p.z, 20, 1.2, 0.02);
			for (int i = 0; i < 12; i++) {
				Fx.particle(level, Colors.dust(0, level.random, 3), p.x, p.y, p.z, 2, 1.6, 0);
			}
			if (age % 6 == 0) {
				level.playSound(null, BlockPos.containing(p), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 4, 0.5f);
			}
		}

		private void impact() {
			removeRock();
			Fx.particle(level, ParticleTypes.EXPLOSION_EMITTER, target.x, target.y + 1, target.z, 6, 3, 0);
			Fx.particle(level, ParticleTypes.END_ROD, target.x, target.y + 1, target.z, 300, 1, 0.8);
			BlockPos pos = BlockPos.containing(target);
			level.playSound(null, pos, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 6, 0.6f);
			level.playSound(null, pos, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 6, 0.8f);
			PaintWorld.effect(level, pos, true, false);
			for (int i = 0; i < 14; i++) {
				double a = i * Math.PI * 2 / 14 + level.random.nextDouble() * 0.3;
				double v = 0.5 + level.random.nextDouble() * 0.6;
				pieces.add(new double[] {target.x, target.y + 1, target.z,
						Math.cos(a) * v, 0.9 + level.random.nextDouble() * 0.5, Math.sin(a) * v});
			}
		}

		private void shockwave(int r) {
			List<BlockPos> targets = new ArrayList<>();
			int cx = (int) Math.floor(target.x), cz = (int) Math.floor(target.z);
			for (int x = -r; x <= r; x++) {
				for (int z = -r; z <= r; z++) {
					if (x * x + z * z <= r * r && done.add(BlockPos.asLong(cx + x, 0, cz + z))) {
						Fx.column(level, cx + x, cz + z, (int) target.y, targets);
					}
				}
			}
			for (int i = 0; i < 48; i++) {
				double a = i * Math.PI / 24;
				double x = target.x + Math.cos(a) * r, z = target.z + Math.sin(a) * r;
				int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z));
				Fx.particle(level, Colors.dust(0, level.random, 3), x, y + 0.5, z, 3, 0.4, 0);
			}
			if (player.level() == level) PaintWorld.paintMany(player, targets, true);
		}

		private void fragments() {
			for (Iterator<double[]> it = pieces.iterator(); it.hasNext();) {
				double[] p = it.next();
				p[0] += p[3];
				p[1] += p[4];
				p[2] += p[5];
				p[4] -= 0.08;
				Fx.particle(level, Colors.dust(0, level.random, 2.5f), p[0], p[1], p[2], 4, 0.2, 0);
				Fx.particle(level, ParticleTypes.FLAME, p[0], p[1], p[2], 2, 0.1, 0.01);
				int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(p[0]), (int) Math.floor(p[2]));
				if (p[4] < 0 && (p[1] <= ground || p[1] < target.y - 16)) {
					BlockPos hit = BlockPos.containing(p[0], Math.max(ground - 1, p[1]), p[2]);
					Fx.particle(level, ParticleTypes.SPLASH, p[0], hit.getY() + 1, p[2], 80, 1.5, 0.2);
					if (player.level() == level) PaintWorld.paintMany(player, Fx.ball(hit, 4), true);
					it.remove();
				}
			}
		}

		private void removeRock() {
			if (rock != null) rock.discard();
			rock = null;
		}

		@Override
		public void cancel() {
			removeRock();
		}
	}
}
