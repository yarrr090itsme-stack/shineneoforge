package com.bloom.mixin.client;

import com.bloom.client.render.BloomPostProcessor;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
	private static final String RENDER_SECTION_LAYER =
		"Lnet/minecraft/client/renderer/LevelRenderer;renderSectionLayer(Lnet/minecraft/client/renderer/RenderType;DDDLorg/joml/Matrix4f;Lorg/joml/Matrix4f;)V";

	/**
	 * Before the solid terrain layer: prepare the bloom source attachment for this frame.
	 */
	@Inject(method = "renderLevel", at = @At(value = "INVOKE", target = RENDER_SECTION_LAYER, ordinal = 0))
	private void shine$prepareBloomSource(CallbackInfo ci) {
		BloomPostProcessor.prepareSourceIfEnabled();
	}

	/**
	 * After the cutout terrain layer (the last opaque one), before entities: run the bloom post chain.
	 */
	@Inject(method = "renderLevel", at = @At(value = "INVOKE", target = RENDER_SECTION_LAYER, ordinal = 2, shift = At.Shift.AFTER))
	private void shine$renderBloom(CallbackInfo ci) {
		BloomPostProcessor.renderIfEnabled();
	}
}
