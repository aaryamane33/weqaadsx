package com.paintworld;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;

public class Shop {
	private static final BlockPos ROOM = new BlockPos(32, 296, 32);
	private static final BlockPos EXIT = ROOM.offset(0, 1, -4);
	private static final String[] NAMES = {"Brush", "Balloon", "Water Gun", "Rain Flare", "Meteor Staff", "Gauntlet"};
	private static final int[] PRICES = {0, 50, 10000, 100000, 500000, 1000000};

	private static BlockPos pedestal(int i) {
		return ROOM.offset(i * 3 - 7, 2, 3);
	}

	public static void init() {
		UseEntityCallback.EVENT.register((user, world, hand, entity, hit) -> {
			if (entity.getTags().contains("paintfx")) return InteractionResult.FAIL;
			int i = shopIndex(entity);
			if (i < 0) return InteractionResult.PASS;
			if (user instanceof ServerPlayer player && hand == InteractionHand.MAIN_HAND) buy(player, i);
			return InteractionResult.SUCCESS;
		});
		AttackEntityCallback.EVENT.register((user, world, hand, entity, hit) ->
				shopIndex(entity) < 0 && !entity.getTags().contains("paintfx") ? InteractionResult.PASS : InteractionResult.FAIL);

		ServerTickEvents.END_SERVER_TICK.register(server -> {
			ServerLevel level = server.overworld();
			PaintData data = PaintData.get(level);
			if (server.getTickCount() % 10 == 0) {
				for (long value : data.portals) {
					BlockPos p = BlockPos.of(value);
					if (level.isLoaded(p)) {
						level.sendParticles(ParticleTypes.PORTAL, p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5, 20, 0.3, 0.8, 0.3, 0.1);
					}
				}
			}
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				if (player.level() != level || !data.portals.contains(player.blockPosition().asLong())) continue;
				if (player.blockPosition().getY() > 270) {
					Long back = data.returns.get(player.getUUID());
					if (back == null) continue;
					BlockPos p = BlockPos.of(back);
					player.teleportTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
				} else {
					buildRoom(player);
					player.teleportTo(ROOM.getX() + 0.5, ROOM.getY() + 1, ROOM.getZ() - 0.5);
				}
			}
		});

		UseBlockCallback.EVENT.register((user, world, hand, hit) -> {
			if (!(user instanceof ServerPlayer player) || hand != InteractionHand.MAIN_HAND || world.dimension() != Level.OVERWORLD) {
				return InteractionResult.PASS;
			}
			for (int i = 0; i < NAMES.length; i++) {
				if (hit.getBlockPos().equals(pedestal(i))) {
					buy(player, i);
					return InteractionResult.SUCCESS;
				}
			}
			return InteractionResult.PASS;
		});
	}

	private static Item[] items() {
		return new Item[] {PaintWorld.brush, PaintWorld.balloon, PaintWorld.roller, PaintWorld.cannon,
				PaintWorld.meteor, PaintWorld.gauntlet};
	}

	private static int shopIndex(Entity entity) {
		for (int i = 0; i < NAMES.length; i++) {
			if (entity.getTags().contains("paintshop" + i)) return i;
		}
		return -1;
	}

	private static void buy(ServerPlayer player, int i) {
		PaintData data = PaintData.get(player.level().getServer().overworld());
		Item[] items = items();
		int owned = data.tiers.getOrDefault(player.getUUID(), 0);
		if (i == 1) {
			buyBalloon(player, data, owned);
			return;
		}
		if (i > owned) {
			int points = data.points.getOrDefault(player.getUUID(), 0);
			if (i > owned + 1) {
				player.displayClientMessage(Component.literal("Buy the " + NAMES[owned + 1] + " first"), true);
				return;
			}
			if (points < PRICES[i]) {
				player.displayClientMessage(Component.literal("Need " + PRICES[i] + " points, you have " + points), true);
				return;
			}
			data.points.put(player.getUUID(), 0);
			data.tiers.put(player.getUUID(), i);
			data.setDirty();
			player.displayClientMessage(Component.literal("You got the " + NAMES[i] + "! Points are now 0"), true);
		}
		PaintWorld.give(player, items[i]);
	}

	// single use, so it is paid for every time and only its price is taken
	private static void buyBalloon(ServerPlayer player, PaintData data, int owned) {
		int points = data.points.getOrDefault(player.getUUID(), 0);
		String problem = null;
		if (player.getInventory().hasAnyMatching(stack -> stack.is(PaintWorld.balloon))) problem = "You already have a balloon";
		else if (points < PRICES[1]) problem = "Need " + PRICES[1] + " points, you have " + points;
		else if (player.getInventory().getFreeSlot() < 0) problem = "Your inventory is full";
		if (problem != null) {
			player.displayClientMessage(Component.literal(problem), true);
			return;
		}
		data.points.put(player.getUUID(), points - PRICES[1]);
		data.tiers.put(player.getUUID(), Math.max(owned, 1));
		data.setDirty();
		PaintWorld.give(player, PaintWorld.balloon);
		player.displayClientMessage(Component.literal("Balloon bought. Points left: " + (points - PRICES[1])), true);
	}

	private static void set(ServerLevel level, BlockPos pos, Block block, List<BlockPos> colored) {
		level.setBlockAndUpdate(pos, block.defaultBlockState());
		colored.add(pos.immutable());
	}

	// base is the bottom-left block of the opening
	private static void frame(ServerLevel level, BlockPos base, Direction side, List<BlockPos> colored) {
		PaintData data = PaintData.get(level);
		for (int w = -1; w <= 2; w++) {
			for (int h = -1; h <= 3; h++) {
				BlockPos p = base.relative(side, w).above(h);
				boolean edge = w == -1 || w == 2 || h == -1 || h == 3;
				set(level, p, edge ? Blocks.CRYING_OBSIDIAN : Blocks.AIR, colored);
				if (h == 0 && !edge) data.portals.add(p.asLong());
			}
		}
		data.setDirty();
	}

	public static void placePortal(ServerPlayer player, BlockPos base) {
		ServerLevel level = player.level();
		if (level.dimension() != Level.OVERWORLD || base.getY() > 260) return;
		Direction side = player.getDirection().getClockWise();
		for (int w = -1; w <= 2; w++) {
			for (int h = 0; h <= 3; h++) {
				if (!level.getBlockState(base.relative(side, w).above(h)).canBeReplaced()) {
					player.displayClientMessage(Component.literal("Find a flat, open spot for the portal"), true);
					return;
				}
			}
		}
		PaintData.get(level).returns.put(player.getUUID(), player.blockPosition().asLong());
		List<BlockPos> colored = new ArrayList<>();
		// the bottom of the frame replaces the ground
		frame(level, base, side, colored);
		PaintWorld.paintMany(player, colored, false);
	}

	private static void buildRoom(ServerPlayer player) {
		ServerLevel level = player.level();
		if (level.getBlockState(ROOM).is(Blocks.SEA_LANTERN)) return;
		List<BlockPos> colored = new ArrayList<>();
		for (int x = -9; x <= 9; x++) {
			for (int z = -5; z <= 5; z++) {
				boolean wall = Math.abs(x) == 9 || Math.abs(z) == 5;
				set(level, ROOM.offset(x, 0, z), x % 3 == 0 && z % 3 == 0 ? Blocks.SEA_LANTERN : Blocks.POLISHED_BLACKSTONE, colored);
				for (int y = 1; y <= 5; y++) {
					if (wall) set(level, ROOM.offset(x, y, z), y <= 2 ? Blocks.BLACK_CONCRETE : Blocks.TINTED_GLASS, colored);
				}
			}
		}
		Item[] items = items();
		for (int i = 0; i < items.length; i++) {
			BlockPos p = pedestal(i);
			set(level, p.below(), Blocks.QUARTZ_PILLAR, colored);
			set(level, p, Blocks.SEA_LANTERN, colored);
			// invisible stand that wears the weapon so it floats above the pedestal
			ArmorStand stand = new ArmorStand(level, p.getX() + 0.5, p.getY() - 0.2, p.getZ() + 0.5);
			stand.setInvisible(true);
			stand.setNoGravity(true);
			stand.setYRot(180);
			stand.setYHeadRot(180);
			stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(items[i]));
			stand.addTag("paintshop" + i);
			stand.setCustomName(Component.literal(NAMES[i] + ": " + (PRICES[i] == 0 ? "Free" : PRICES[i])));
			stand.setCustomNameVisible(true);
			level.addFreshEntity(stand);
		}
		frame(level, EXIT, Direction.EAST, colored);
		PaintWorld.paintMany(player, colored, false);
	}
}
