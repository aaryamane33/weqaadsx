package com.paintworld;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;

/** Paint colour picked per player. Mode 0 is rainbow. */
public class Colors {
	private static final String[] NAMES = {"Rainbow", "Red", "Orange", "Yellow", "Green", "Blue", "Purple", "Pink"};
	private static final int[] RGB = {0, 0xE5262B, 0xFF8A1E, 0xFFD82B, 0x37C84A, 0x2388FF, 0x9B45E8, 0xFF5FB0};
	private static final Map<UUID, Integer> MODE = new HashMap<>();

	public static void next(ServerPlayer player) {
		int mode = (mode(player) + 1) % NAMES.length;
		MODE.put(player.getUUID(), mode);
		player.displayClientMessage(Component.literal("Paint colour: " + NAMES[mode]), true);
	}

	public static int mode(ServerPlayer player) {
		return MODE.getOrDefault(player.getUUID(), 0);
	}

	public static int rgb(int mode, RandomSource random) {
		return RGB[mode == 0 ? 1 + random.nextInt(RGB.length - 1) : mode];
	}

	public static DustParticleOptions dust(int mode, RandomSource random, float size) {
		return new DustParticleOptions(rgb(mode, random), size);
	}
}
