package com.bloom.mixin.client;

import com.bloom.client.selection.BloomSelection;
import com.bloom.client.selection.BloomSelectionState;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SectionCompiler.class)
public abstract class SectionCompilerMixin {
	// NeoForge adds an overload taking additional section renderers; the 4-argument variant just delegates to it.
	private static final String COMPILE =
		"compile(Lnet/minecraft/core/SectionPos;Lnet/minecraft/client/renderer/chunk/RenderChunkRegion;Lcom/mojang/blaze3d/vertex/VertexSorting;Lnet/minecraft/client/renderer/SectionBufferBuilderPack;Ljava/util/List;)Lnet/minecraft/client/renderer/chunk/SectionCompiler$Results;";

	@WrapOperation(
		method = COMPILE,
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/block/BlockRenderDispatcher;renderLiquid(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/BlockAndTintGetter;Lcom/mojang/blaze3d/vertex/VertexConsumer;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/material/FluidState;)V"
		)
	)
	private void bloom$markSelectedFluid(
		BlockRenderDispatcher dispatcher,
		BlockPos blockPos,
		BlockAndTintGetter level,
		VertexConsumer vertexConsumer,
		BlockState blockState,
		FluidState fluidState,
		Operation<Void> original
	) {
		double previous = BloomSelectionState.pushFluidStrength(BloomSelection.getFluidSourceStrength(fluidState));
		try {
			original.call(dispatcher, blockPos, level, vertexConsumer, blockState, fluidState);
		} finally {
			BloomSelectionState.popFluidStrength(previous);
		}
	}

	@WrapOperation(
		method = COMPILE,
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/block/BlockRenderDispatcher;renderBatched(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/BlockAndTintGetter;Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;ZLnet/minecraft/util/RandomSource;Lnet/neoforged/neoforge/client/model/data/ModelData;Lnet/minecraft/client/renderer/RenderType;)V"
		)
	)
	private void bloom$markSelectedBlock(
		BlockRenderDispatcher dispatcher,
		BlockState blockState,
		BlockPos blockPos,
		BlockAndTintGetter level,
		PoseStack poseStack,
		VertexConsumer vertexConsumer,
		boolean checkSides,
		RandomSource random,
		ModelData modelData,
		RenderType renderType,
		Operation<Void> original
	) {
		double previous = BloomSelectionState.pushBlockStrength(BloomSelection.getBlockSourceStrength(blockState));
		try {
			original.call(dispatcher, blockState, blockPos, level, poseStack, vertexConsumer, checkSides, random, modelData, renderType);
		} finally {
			BloomSelectionState.popBlockStrength(previous);
		}
	}
}
