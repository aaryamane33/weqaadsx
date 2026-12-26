package com.paintworld;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/** Runs the animations that last more than one tick. */
public class Fx {
	public interface Task {
		/** Returns true when finished. */
		boolean tick();

		default void cancel() {}
	}

	private static final List<Task> TASKS = new ArrayList<>();

	public static void add(Task task) {
		TASKS.add(task);
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> TASKS.removeIf(Task::tick));
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			TASKS.forEach(Task::cancel);
			TASKS.clear();
		});
	}

	/** Particle that is also visible from far away. */
	public static void particle(ServerLevel level, ParticleOptions type, double x, double y, double z,
			int count, double spread, double speed) {
		level.sendParticles(type, true, true, x, y, z, count, spread, spread, spread, speed);
	}

	/** Adds the visible blocks of one column, from the top down to a little below baseY. */
	public static void column(ServerLevel level, int x, int z, int baseY, List<BlockPos> out) {
		if (!level.isLoaded(new BlockPos(x, baseY, z))) return;
		int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
		int bottom = Math.max(level.getMinY(), Math.min(top, baseY) - 8);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int y = top; y >= bottom; y--) {
			pos.set(x, y, z);
			BlockState state = level.getBlockState(pos);
			if (state.isAir()) continue;
			for (Direction side : Direction.values()) {
				if (!level.getBlockState(pos.relative(side)).isSolidRender()) {
					out.add(pos.immutable());
					break;
				}
			}
		}
	}

	public static List<BlockPos> ball(BlockPos center, int r) {
		List<BlockPos> out = new ArrayList<>();
		for (BlockPos p : BlockPos.betweenClosed(center.offset(-r, -r, -r), center.offset(r, r, r))) {
			if (p.distSqr(center) <= r * r + 1) out.add(p.immutable());
		}
		return out;
	}
}
