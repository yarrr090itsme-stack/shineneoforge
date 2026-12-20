package com.bloom.mixin.client.vanilla;

import com.bloom.client.render.BloomSourceRenderer;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Vanilla chunk rendering: draws solid/cutout terrain into the main colour attachment and the bloom attachment at once.
 * Not applied when Sodium is installed.
 */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererSectionLayerMixin {
	@Inject(method = "renderSectionLayer", at = @At("HEAD"))
	private void shine$beginBloomCapture(RenderType renderType, double x, double y, double z, Matrix4f frustumMatrix, Matrix4f projectionMatrix, CallbackInfo ci) {
		BloomSourceRenderer.beginVanillaLayer(renderType);
	}

	@ModifyExpressionValue(
		method = "renderSectionLayer",
		at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;getShader()Lnet/minecraft/client/renderer/ShaderInstance;")
	)
	private ShaderInstance shine$useBloomTerrainShader(ShaderInstance original) {
		return BloomSourceRenderer.substituteShader(original);
	}

	/**
	 * Stop writing the bloom attachment as soon as the section draws are done, before NeoForge's render stage
	 * event lets other mods draw into the main target.
	 */
	@Inject(method = "renderSectionLayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ShaderInstance;clear()V"))
	private void shine$endBloomCaptureAfterDraws(CallbackInfo ci) {
		BloomSourceRenderer.endCapture();
	}

	@Inject(method = "renderSectionLayer", at = @At("RETURN"))
	private void shine$endBloomCapture(CallbackInfo ci) {
		BloomSourceRenderer.endCapture();
	}
}
