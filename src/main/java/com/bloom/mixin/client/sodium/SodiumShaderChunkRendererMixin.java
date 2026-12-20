package com.bloom.mixin.client.sodium;

import com.bloom.client.render.BloomSourceRenderer;
import net.caffeinemc.mods.sodium.client.gl.shader.GlProgram;
import net.caffeinemc.mods.sodium.client.render.chunk.ShaderChunkRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.TerrainRenderPass;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ShaderChunkRenderer.class, remap = false)
public abstract class SodiumShaderChunkRendererMixin {
	@Inject(method = "begin", at = @At("HEAD"), require = 0)
	private void shine$enableBloomAttachment(TerrainRenderPass pass, CallbackInfo ci) {
		if (!pass.isTranslucent()) {
			// Sodium draws terrain straight into the main framebuffer.
			BloomSourceRenderer.beginCapture(Minecraft.getInstance().getMainRenderTarget());
		}
	}

	@Inject(method = "end", at = @At("RETURN"), require = 0)
	private void shine$disableBloomAttachment(TerrainRenderPass pass, CallbackInfo ci) {
		BloomSourceRenderer.endCapture();
	}

	@Redirect(
		method = "createShader",
		at = @At(
			value = "INVOKE",
			target = "Lnet/caffeinemc/mods/sodium/client/gl/shader/GlProgram$Builder;bindFragmentData(Ljava/lang/String;I)Lnet/caffeinemc/mods/sodium/client/gl/shader/GlProgram$Builder;"
		),
		require = 0
	)
	private GlProgram.Builder shine$bindBloomFragmentOutput(GlProgram.Builder builder, String name, int index) {
		return builder.bindFragmentData(name, index).bindFragmentData("bloomColor", 1);
	}
}
