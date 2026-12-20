package com.bloom.mixin.client;

import com.bloom.client.selection.BloomSelectionState;
import com.bloom.client.selection.BloomSourceEncoding;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(ModelBlockRenderer.class)
public abstract class ModelBlockRendererMixin {
	@ModifyArg(
		method = "putQuadData",
		at = @At(
			value = "INVOKE",
			target = "Lcom/mojang/blaze3d/vertex/VertexConsumer;putBulkData(Lcom/mojang/blaze3d/vertex/PoseStack$Pose;Lnet/minecraft/client/renderer/block/model/BakedQuad;[FFFFF[IIZ)V"
		),
		index = 7
	)
	private int[] bloom$forceSelectedBlockLight(int[] lightmaps) {
		double sourceStrength = BloomSelectionState.getBlockStrength();
		int[] encoded = lightmaps.clone();
		for (int i = 0; i < encoded.length; i++) {
			encoded[i] = BloomSourceEncoding.encodePackedLight(encoded[i], sourceStrength);
		}
		return encoded;
	}
}
