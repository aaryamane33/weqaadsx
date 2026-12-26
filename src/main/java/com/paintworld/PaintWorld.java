package com.paintworld;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class PaintWorld implements ModInitializer {
	public static Item brush, balloon, roller, cannon, meteor, gauntlet, portal, meteorRock;

	@Override
	public void onInitialize() {
		brush = register("paint_brush", PaintBrushItem::new);
		balloon = register("water_balloon", BalloonItem::new);
		roller = register("paint_roller", WaterGunItem::new);
		cannon = register("paint_cannon", RainFlareItem::new);
		meteor = register("paint_meteor", MeteorItem::new);
		gauntlet = register("color_gauntlet", GauntletItem::new);
		portal = register("paint_portal", PortalItem::new);
		meteorRock = register("meteor_rock", Item::new);
		Shop.init();
		Shots.init();
		Fx.init();

		PayloadTypeRegistry.playS2C().register(PaintPayload.TYPE, PaintPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(EffectPayload.TYPE, EffectPayload.CODEC);

		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			ServerPlayer player = handler.getPlayer();
			sendAll(player);
			give(player, brush);
			give(player, portal);
		});
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, from, to) -> sendAll(player));

		CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> dispatcher.register(
				Commands.literal("paintpoints").then(Commands.literal("add").then(
						Commands.argument("amount", IntegerArgumentType.integer(1)).executes(context -> {
							addPoints(context.getSource().getPlayerOrException(),
									IntegerArgumentType.getInteger(context, "amount"));
							return 1;
						})))));
	}

	private static Item register(String name, Function<Item.Properties, Item> factory) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("paintworld", name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(new Item.Properties().setId(key).stacksTo(1)));
	}

	public static void give(ServerPlayer player, Item item) {
		if (!player.getInventory().hasAnyMatching(stack -> stack.is(item))) {
			player.getInventory().add(new ItemStack(item));
		}
	}

	public static void paint(ServerPlayer player, BlockPos pos) {
		paintMany(player, List.of(pos), true);
	}

	public static void paintMany(ServerPlayer player, List<BlockPos> targets, boolean score) {
		ServerLevel level = player.level();
		PaintData data = PaintData.get(level);
		if (data.all) return;
		List<Long> fresh = new ArrayList<>();
		for (BlockPos pos : targets) {
			if (!level.getBlockState(pos).isAir() && data.painted.add(pos.asLong())) fresh.add(pos.asLong());
		}
		if (fresh.isEmpty()) return;
		data.setDirty();
		PaintPayload payload = new PaintPayload(false, false, fresh);
		for (ServerPlayer other : level.players()) {
			ServerPlayNetworking.send(other, payload);
		}
		if (score) addPoints(player, fresh.size());
	}

	public static void effect(ServerPlayer player, BlockPos center, boolean toColor, boolean wave) {
		ServerPlayNetworking.send(player, new EffectPayload(center.asLong(), toColor, wave));
	}

	/** Flash for everyone near the spot. */
	public static void effect(ServerLevel level, BlockPos center, boolean toColor, boolean wave) {
		for (ServerPlayer player : level.players()) {
			if (player.blockPosition().closerThan(center, 96)) effect(player, center, toColor, wave);
		}
	}

	private static void addPoints(ServerPlayer player, int amount) {
		PaintData data = PaintData.get(player.level().getServer().overworld());
		int total = data.points.merge(player.getUUID(), amount, Integer::sum);
		data.setDirty();
		player.displayClientMessage(Component.literal("Paint points: " + total), true);
	}

	private static void sendAll(ServerPlayer player) {
		List<Long> all = new ArrayList<>(PaintData.get(player.level()).painted);
		int start = 0;
		do {
			int end = Math.min(start + 10000, all.size());
			ServerPlayNetworking.send(player, new PaintPayload(start == 0, PaintData.get(player.level()).all, List.copyOf(all.subList(start, end))));
			start = end;
		} while (start < all.size());
	}
}
