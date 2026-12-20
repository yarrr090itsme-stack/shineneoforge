package com.bloom.client.render;

import com.bloom.BloomMod;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

/**
 * Captures the bloom source (emissive colour + encoded per-block strength) of opaque terrain.
 * <p>
 * Opaque terrain is drawn with a second colour attachment bound to the main framebuffer (MRT). The terrain shaders
 * write the regular colour to location 0 and the bloom source to location 1, so the depth test resolves occlusion
 * for both outputs at once.
 */
public final class BloomSourceRenderer {
	private static final int BLOOM_ATTACHMENT = GL30.GL_COLOR_ATTACHMENT1;
	private static final int[] MRT_DRAW_BUFFERS = new int[] { GL30.GL_COLOR_ATTACHMENT0, BLOOM_ATTACHMENT };
	private static final float[] CLEAR_COLOR = new float[] { 0.0F, 0.0F, 0.0F, 0.0F };

	private static ShaderInstance solidShader;
	private static ShaderInstance cutoutMippedShader;
	private static ShaderInstance cutoutShader;

	private static TextureTarget sourceTarget;
	private static boolean preparedThisFrame;
	private static boolean clearPending;
	private static int capturingFramebuffer = -1;
	private static RenderType capturingLayer;
	private static boolean loggedAttachmentFailure;

	private BloomSourceRenderer() {
	}

	public static void registerShaders(RegisterShadersEvent event) {
		try {
			event.registerShader(
				new ShaderInstance(event.getResourceProvider(), id("rendertype_solid_bloom"), DefaultVertexFormat.BLOCK),
				shader -> solidShader = shader
			);
			event.registerShader(
				new ShaderInstance(event.getResourceProvider(), id("rendertype_cutout_mipped_bloom"), DefaultVertexFormat.BLOCK),
				shader -> cutoutMippedShader = shader
			);
			event.registerShader(
				new ShaderInstance(event.getResourceProvider(), id("rendertype_cutout_bloom"), DefaultVertexFormat.BLOCK),
				shader -> cutoutShader = shader
			);
		} catch (IOException e) {
			throw new RuntimeException("Failed to load Shine terrain shaders", e);
		}
	}

	public static void reset() {
		endCapture();
		if (sourceTarget != null) {
			sourceTarget.destroyBuffers();
			sourceTarget = null;
		}
		preparedThisFrame = false;
		clearPending = false;
		loggedAttachmentFailure = false;
	}

	public static void skipFrame() {
		endCapture();
		preparedThisFrame = false;
		clearPending = false;
	}

	/**
	 * Called once per frame before opaque terrain is drawn.
	 */
	public static void prepareSource() {
		preparedThisFrame = false;
		RenderTarget mainTarget = Minecraft.getInstance().getMainRenderTarget();
		if (mainTarget == null || mainTarget.width <= 0 || mainTarget.height <= 0) {
			return;
		}

		if (sourceTarget == null) {
			sourceTarget = new TextureTarget(mainTarget.width, mainTarget.height, false, Minecraft.ON_OSX);
			sourceTarget.setClearColor(0.0F, 0.0F, 0.0F, 0.0F);
			sourceTarget.setFilterMode(GL11.GL_LINEAR);
		} else if (sourceTarget.width != mainTarget.width || sourceTarget.height != mainTarget.height) {
			sourceTarget.resize(mainTarget.width, mainTarget.height, Minecraft.ON_OSX);
			sourceTarget.setFilterMode(GL11.GL_LINEAR);
		}

		// Cleared lazily by the first capturing pass of the frame, while the main framebuffer is bound anyway.
		clearPending = true;
		preparedThisFrame = true;
	}

	public static void finishFrame() {
		endCapture();
		if (preparedThisFrame && clearPending && sourceTarget != null) {
			// Nothing was captured this frame; make sure stale data from the previous frame is not reused.
			sourceTarget.clear(Minecraft.ON_OSX);
			Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
			clearPending = false;
		}
	}

	public static RenderTarget getSourceTarget() {
		return preparedThisFrame ? sourceTarget : null;
	}

	public static boolean hasPreparedSourceThisFrame() {
		return preparedThisFrame && sourceTarget != null;
	}

	public static boolean isCapturing() {
		return capturingFramebuffer != -1;
	}

	// --- Vanilla section rendering -------------------------------------------------------------------------------

	public static void beginVanillaLayer(RenderType renderType) {
		if (getBloomShader(renderType) == null) {
			return;
		}
		if (beginCapture(Minecraft.getInstance().getMainRenderTarget())) {
			capturingLayer = renderType;
		}
	}

	public static ShaderInstance substituteShader(ShaderInstance original) {
		if (!isCapturing() || capturingLayer == null) {
			return original;
		}
		ShaderInstance replacement = getBloomShader(capturingLayer);
		return replacement != null ? replacement : original;
	}

	private static ShaderInstance getBloomShader(RenderType renderType) {
		if (renderType == RenderType.solid()) {
			return solidShader;
		}
		if (renderType == RenderType.cutoutMipped()) {
			return cutoutMippedShader;
		}
		if (renderType == RenderType.cutout()) {
			return cutoutShader;
		}
		return null;
	}

	// --- Shared MRT handling (vanilla + Sodium) -------------------------------------------------------------------

	/**
	 * Attaches the bloom texture to the target's framebuffer and enables both draw buffers.
	 *
	 * @return whether capture is active
	 */
	public static boolean beginCapture(RenderTarget target) {
		if (!preparedThisFrame || target == null || sourceTarget == null || isCapturing()) {
			return false;
		}

		int framebufferId = target.frameBufferId;
		if (framebufferId <= 0) {
			return false;
		}

		GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, framebufferId);
		GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, BLOOM_ATTACHMENT, GL11.GL_TEXTURE_2D, sourceTarget.getColorTextureId(), 0);
		int status = GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
		if (status != GL30.GL_FRAMEBUFFER_COMPLETE) {
			if (!loggedAttachmentFailure) {
				BloomMod.LOGGER.warn("Shine bloom attachment framebuffer is incomplete: 0x{}", Integer.toHexString(status));
				loggedAttachmentFailure = true;
			}
			GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, BLOOM_ATTACHMENT, GL11.GL_TEXTURE_2D, 0, 0);
			GL20.glDrawBuffers(GL30.GL_COLOR_ATTACHMENT0);
			return false;
		}

		GL20.glDrawBuffers(MRT_DRAW_BUFFERS);
		if (clearPending) {
			GL30.glClearBufferfv(GL11.GL_COLOR, 1, CLEAR_COLOR);
			clearPending = false;
		}
		capturingFramebuffer = framebufferId;
		return true;
	}

	public static void endCapture() {
		capturingLayer = null;
		if (capturingFramebuffer == -1) {
			return;
		}

		RenderSystem.assertOnRenderThread();
		GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, capturingFramebuffer);
		GL20.glDrawBuffers(GL30.GL_COLOR_ATTACHMENT0);
		GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, BLOOM_ATTACHMENT, GL11.GL_TEXTURE_2D, 0, 0);
		capturingFramebuffer = -1;
	}

	private static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(BloomMod.MOD_ID, path);
	}
}
