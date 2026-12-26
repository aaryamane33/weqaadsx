package com.paintworld;

import java.util.*;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

public class PaintData extends SavedData {
	public final Set<Long> painted = new HashSet<>();
	public final Map<UUID, Integer> points = new HashMap<>();

	public final Map<UUID, Integer> tiers = new HashMap<>();
	public final Map<UUID, Long> returns = new HashMap<>();
	public final Set<Long> portals = new HashSet<>();
	public boolean all;

	public PaintData() {}

	private PaintData(List<Long> list, Map<UUID, Integer> map, Map<UUID, Integer> t, Map<UUID, Long> r,
			List<Long> p, boolean everything) {
		tiers.putAll(t);
		returns.putAll(r);
		portals.addAll(p);
		all = everything;
		painted.addAll(list);
		points.putAll(map);
	}

	private static final Codec<PaintData> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.LONG.listOf().fieldOf("painted").forGetter(d -> new ArrayList<>(d.painted)),
			Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.INT).fieldOf("points").forGetter(d -> d.points),
			Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.INT).optionalFieldOf("tiers", Map.of()).forGetter(d -> d.tiers),
			Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.LONG).optionalFieldOf("returns", Map.of()).forGetter(d -> d.returns),
			Codec.LONG.listOf().optionalFieldOf("portals", List.of()).forGetter(d -> new ArrayList<>(d.portals)),
			Codec.BOOL.optionalFieldOf("all", false).forGetter(d -> d.all)
	).apply(i, PaintData::new));

	private static final SavedDataType<PaintData> TYPE =
			new SavedDataType<>("paintworld_data", PaintData::new, CODEC, null);

	public static PaintData get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(TYPE);
	}
}
