package com.paintworld;

import it.unimi.dsi.fastutil.ints.IntList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

public class Snap {
	public static void run(ServerPlayer player, boolean toColor) {
		ServerLevel level = player.level();
		if (PaintData.get(level).all == toColor) {
			player.displayClientMessage(Component.literal(toColor
					? "The world is already in colour. Sneak and snap to reverse."
					: "The world is not fully coloured yet"), true);
			return;
		}
		for (ServerLevel each : level.getServer().getAllLevels()) {
			PaintData data = PaintData.get(each);
			data.all = toColor;
			if (!toColor) data.painted.clear();
			data.setDirty();
		}
		for (ServerPlayer other : level.getServer().getPlayerList().getPlayers()) {
			PaintWorld.effect(other, player.blockPosition(), toColor, true);
		}
		level.playSound(null, player.blockPosition(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 8, 1.6f);
		if (toColor) comeAlive(player);
	}

	private static void comeAlive(ServerPlayer player) {
		ServerLevel level = player.level();
		long time = level.getDayTime();
		level.setDayTime(time - time % 24000 + 24000); // next sunrise
		level.setWeatherParameters(12000, 0, false, false);
		BlockPos center = player.blockPosition();
		Block[] flowers = {Blocks.POPPY, Blocks.DANDELION, Blocks.CORNFLOWER, Blocks.ALLIUM, Blocks.OXEYE_DAISY,
				Blocks.PINK_TULIP, Blocks.ORANGE_TULIP, Blocks.BLUE_ORCHID};
		Fx.add(new Fx.Task() {
			private int age;

			@Override
			public boolean tick() {
				age++;
				// flowers pop up in a growing circle
				double radius = age / 4.0;
				for (int i = 0; i < 3; i++) {
					double a = level.random.nextDouble() * Math.PI * 2;
					int x = center.getX() + (int) Math.round(Math.cos(a) * radius);
					int z = center.getZ() + (int) Math.round(Math.sin(a) * radius);
					BlockPos pos = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
					BlockState flower = flowers[level.random.nextInt(flowers.length)].defaultBlockState();
					if (level.getBlockState(pos).isAir() && flower.canSurvive(level, pos)) {
						level.setBlockAndUpdate(pos, flower);
						Fx.particle(level, Colors.dust(0, level.random, 1.5f), x + 0.5, pos.getY() + 0.5, z + 0.5, 6, 0.3, 0);
					}
				}
				if (age % 12 == 0) firework(level, center);
				return age >= 120;
			}
		});
	}

	private static void firework(ServerLevel level, BlockPos center) {
		ItemStack rocket = new ItemStack(Items.FIREWORK_ROCKET);
		FireworkExplosion burst = new FireworkExplosion(FireworkExplosion.Shape.LARGE_BALL,
				IntList.of(Colors.rgb(0, level.random), Colors.rgb(0, level.random)), IntList.of(0xFFFFFF), true, true);
		rocket.set(DataComponents.FIREWORKS, new Fireworks(1, List.of(burst)));
		double x = center.getX() + level.random.nextInt(21) - 10;
		double z = center.getZ() + level.random.nextInt(21) - 10;
		level.addFreshEntity(new FireworkRocketEntity(level, x, center.getY() + 2, z, rocket));
	}
}
