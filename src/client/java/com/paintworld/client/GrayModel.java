package com.paintworld.client;

import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;

public class GrayModel extends WrapperBlockStateModel {
	public GrayModel(BlockStateModel wrapped) {
		super(wrapped);
	}

	@Override
	public void emitQuads(QuadEmitter emitter, BlockAndTintGetter view, BlockPos pos, BlockState state,
			RandomSource random, Predicate<Direction> cullTest) {
		if (PaintWorldClient.colored(pos)) {
			super.emitQuads(emitter, view, pos, state, random, cullTest);
			return;
		}
		emitter.pushTransform(quad -> {
			for (int i = 0; i < 4; i++) {
				quad.color(i, (quad.color(i) & 0x00FFFFFF) | 0xFE000000);
			}
			return true;
		});
		super.emitQuads(emitter, view, pos, state, random, cullTest);
		emitter.popTransform();
	}

	@Override
	public Object createGeometryKey(BlockAndTintGetter view, BlockPos pos, BlockState state, RandomSource random) {
		return null;
	}
}
