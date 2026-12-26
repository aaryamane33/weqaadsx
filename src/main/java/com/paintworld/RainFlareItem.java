package com.paintworld;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Calls a round rain cloud that travels forward and colours everything under it. */
public class RainFlareItem extends Item {
	private static final int RADIUS = 15;
	private static final int LAUNCH = 15;
	private static final int DURATION = 100; // 5 seconds
	private static final double SPEED = 0.3; // blocks per tick
	private static final int HEIGHT = 14;

	public RainFlareItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player user, InteractionHand hand) {
		if (user instanceof ServerPlayer player) {
			if (player.isShiftKeyDown()) {
				Colors.next(player);
			} else {
				Fx.add(new Storm(player));
				player.getCooldowns().addCooldown(player.getItemInHand(hand), 600);
				player.level().playSound(null, player.blockPosition(), SoundEvents.FIREWORK_ROCKET_LAUNCH,
						SoundSource.PLAYERS, 2, 0.8f);
			}
		}
		return InteractionResult.SUCCESS;
	}

	private static class Storm implements Fx.Task {
		private final ServerPlayer player;
		private final ServerLevel level;
		private final Vec3 start, dir;
		private final int mode;
		private final List<double[]> drops = new ArrayList<>();
		private final Set<Long> done = new HashSet<>();
		private int age;

		Storm(ServerPlayer player) {
			this.player = player;
			this.level = player.level();
			this.start = player.position();
			double yaw = Math.toRadians(player.getYRot());
			this.dir = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
			this.mode = Colors.mode(player);
		}

		@Override
		public boolean tick() {
			age++;
			if (age <= LAUNCH) {
				double y = start.y + 1.5 + HEIGHT * age / (double) LAUNCH;
				Fx.particle(level, ParticleTypes.FIREWORK, start.x, y, start.z, 6, 0.1, 0.02);
				Fx.particle(level, Colors.dust(mode, level.random, 2), start.x, y, start.z, 8, 0.2, 0);
				return false;
			}
			int t = age - LAUNCH;
			Vec3 c = start.add(dir.scale(SPEED * t));
			double r = Math.min(RADIUS, 2 + t * 0.7);
			if (t <= DURATION) {
				cloud(c, r, t);
				paint(c, r);
			}
			rain();
			return t > DURATION && drops.isEmpty();
		}

		private double[] point(Vec3 c, double r) {
			double a = level.random.nextDouble() * Math.PI * 2;
			double d = Math.sqrt(level.random.nextDouble()) * r;
			return new double[] {c.x + Math.cos(a) * d, start.y + HEIGHT, c.z + Math.sin(a) * d};
		}

		private void cloud(Vec3 c, double r, int t) {
			if (t % 3 == 0) {
				for (int i = 0; i < 25; i++) {
					double[] p = point(c, r);
					Fx.particle(level, ParticleTypes.CLOUD, p[0], p[1] + 0.5, p[2], 3, 0.8, 0.01);
				}
				// ring on the ground showing the edge of the rain
				for (int i = 0; i < 36; i++) {
					double a = i * Math.PI / 18;
					double x = c.x + Math.cos(a) * r, z = c.z + Math.sin(a) * r;
					int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z));
					Fx.particle(level, Colors.dust(mode, level.random, 1.5f), x, y + 0.2, z, 1, 0, 0);
				}
			}
			for (int i = 0; i < 6; i++) drops.add(point(c, r));
			if (t % 8 == 0) {
				level.playSound(null, BlockPos.containing(c.x, start.y, c.z), SoundEvents.PLAYER_SPLASH,
						SoundSource.WEATHER, 1, 1.4f);
			}
		}

		private void rain() {
			for (Iterator<double[]> it = drops.iterator(); it.hasNext();) {
				double[] p = it.next();
				p[1] -= 0.9;
				int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(p[0]), (int) Math.floor(p[2]));
				if (p[1] <= ground || p[1] < start.y - 12) {
					Fx.particle(level, ParticleTypes.SPLASH, p[0], Math.max(p[1], ground) + 0.1, p[2], 5, 0.2, 0.05);
					it.remove();
				} else {
					Fx.particle(level, Colors.dust(mode, level.random, 1), p[0], p[1], p[2], 1, 0, 0);
				}
			}
		}

		private void paint(Vec3 c, double r) {
			List<BlockPos> targets = new ArrayList<>();
			int n = (int) Math.ceil(r);
			int cx = (int) Math.floor(c.x), cz = (int) Math.floor(c.z);
			for (int x = -n; x <= n; x++) {
				for (int z = -n; z <= n; z++) {
					if (x * x + z * z > r * r) continue;
					if (done.add(BlockPos.asLong(cx + x, 0, cz + z))) {
						Fx.column(level, cx + x, cz + z, (int) start.y, targets);
					}
				}
			}
			// only score in the dimension where it was cast
			if (player.level() == level) PaintWorld.paintMany(player, targets, true);
		}
	}
}
