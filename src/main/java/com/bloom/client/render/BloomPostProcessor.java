package com.bloom.client.render;

import com.bloom.BloomMod;
import com.bloom.client.compat.IrisCompat;
import com.bloom.client.config.BloomConfig;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.shaders.BlendMode;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.io.IOException;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EffectInstance;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

/**
 * Turns the captured bloom source into a blurred mip pyramid and adds it back onto the main framebuffer.
 * <p>
 * Runs right after opaque terrain, before entities, block entities and translucent geometry are drawn, so those still
 * occlude the glow.
 */
public final class BloomPostProcessor {
	private static final String EXTRACT_EFFECT = BloomMod.MOD_ID + ":bloom_extract";
	private static final String DOWNSAMPLE_EFFECT = BloomMod.MOD_ID + ":bloom_downsample";
	private static final String COMPOSITE_EFFECT = BloomMod.MOD_ID + ":bloom_composite";
	private static final int MAX_ACTIVE_LEVELS = BloomConfig.MAX_BLUR_PASSES + 3;
	private static final float UNIFORM_EPSILON = 1.0E-5F;
	private static final float DEFAULT_NEAR_PLANE = 0.05F;
	private static final float DISTANCE_FADE_RANGE = 2.0F;
	private static final float SOURCE_STRENGTH_SCALE = 5.0F;
	private static final float FIRST_EXTRA_LEVEL_RADIUS = 100.0F;
	private static final float SECOND_EXTRA_LEVEL_RADIUS = 200.0F;
	private static final float RADIUS_RESPONSE_EXPONENT = 1.5F;
	private static final double WEIGHT_DISTRIBUTION_DENOMINATOR = 1.15D;
	private static final float[] BASE_LEVEL_FACTORS = new float[] { 1.0F, 0.8F, 0.6F, 0.4F, 0.2F, 0.1F };
	private static final String[] LEVEL_NAMES = new String[] { "Half", "Quarter", "Eighth", "Sixteenth", "Thirtysecond", "Sixtyfourth" };
	private static final BlendMode OPAQUE_BLEND = new BlendMode();

	private static boolean warnedEffectLoadFailure;
	private static boolean effectsFailed;
	private static boolean irisCompatibilityDisabled;
	private static String irisCompatibilityMessage;
	private static EffectInstance extractEffect;
	private static EffectInstance downsampleEffect;
	private static EffectInstance compositeEffect;
	private static final TextureTarget[] levelTargets = new TextureTarget[MAX_ACTIVE_LEVELS];
	private static TextureTarget depthCopyTarget;

	private BloomPostProcessor() {
	}

	public static boolean toggleFromKeybind() {
		BloomConfig.Data config = BloomConfig.get();
		config.enabled = !config.enabled;
		BloomConfig.save();
		if (!config.enabled) {
			releaseTargets();
		}
		return config.enabled;
	}

	public static void onConfigSaved() {
		warnedEffectLoadFailure = false;
		effectsFailed = false;
		releaseTargets();
	}

	public static void onResourcesReloaded() {
		RenderSystem.recordRenderCall(() -> {
			closeEffects();
			effectsFailed = false;
			warnedEffectLoadFailure = false;
		});
	}

	/**
	 * Called once per frame before opaque terrain is rendered.
	 */
	public static void prepareSourceIfEnabled() {
		BloomConfig.Data config = BloomConfig.get();
		Minecraft minecraft = Minecraft.getInstance();
		if (!config.enabled || minecraft.level == null || shouldSkipForIrisCompatibility()) {
			BloomSourceRenderer.skipFrame();
			return;
		}

		BloomSourceRenderer.prepareSource();
	}

	/**
	 * Called once per frame after opaque terrain (solid, cutout mipped, cutout) has been rendered.
	 */
	public static void renderIfEnabled() {
		BloomSourceRenderer.finishFrame();

		BloomConfig.Data config = BloomConfig.get();
		if (!config.enabled || IrisCompat.shouldDisableBloom()) {
			return;
		}

		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.level == null || config.strength <= 1.0E-4) {
			return;
		}

		RenderTarget bloomSourceTarget = BloomSourceRenderer.getSourceTarget();
		if (bloomSourceTarget == null || !BloomSourceRenderer.hasPreparedSourceThisFrame()) {
			return;
		}
		if (!ensureEffects()) {
			return;
		}

		RenderTarget mainTarget = minecraft.getMainRenderTarget();
		int baseLevels = getBaseLevels(config.blurPassCount);
		int activeLevels = getActiveLevels(config.blurPassCount, config.radius);
		ensureTargets(mainTarget, activeLevels);

		depthCopyTarget.copyDepthFrom(mainTarget);

		RenderSystem.disableDepthTest();
		RenderSystem.depthMask(false);
		try {
			runExtract(config, bloomSourceTarget, minecraft.gameRenderer.getDepthFar());
			for (int level = 1; level < activeLevels; level++) {
				TextureTarget input = levelTargets[level - 1];
				downsampleEffect.setSampler("InSampler", input::getColorTextureId);
				downsampleEffect.safeGetUniform("InSize").set((float) input.width, (float) input.height);
				runPass(downsampleEffect, levelTargets[level]);
			}
			runComposite(config, mainTarget, activeLevels, baseLevels, minecraft.gameRenderer.getDepthFar());
		} finally {
			OPAQUE_BLEND.apply();
			RenderSystem.defaultBlendFunc();
			RenderSystem.depthMask(true);
			RenderSystem.depthFunc(GL11.GL_LEQUAL);
			mainTarget.bindWrite(true);
		}
	}

	private static void runExtract(BloomConfig.Data config, RenderTarget sourceTarget, float farPlane) {
		extractEffect.setSampler("DepthSampler", depthCopyTarget::getDepthTextureId);
		extractEffect.setSampler("SourceSampler", sourceTarget::getColorTextureId);
		extractEffect.safeGetUniform("Threshold").set((float) config.threshold);
		extractEffect.safeGetUniform("HighlightClamp").set((float) config.highlightClamp);
		extractEffect.safeGetUniform("SoftKnee").set((float) config.softKnee);
		extractEffect.safeGetUniform("MaxDistance").set((float) config.bloomDistance);
		extractEffect.safeGetUniform("NearPlane").set(DEFAULT_NEAR_PLANE);
		extractEffect.safeGetUniform("FarPlane").set(farPlane);
		extractEffect.safeGetUniform("SourceStrengthScale").set(SOURCE_STRENGTH_SCALE);
		extractEffect.safeGetUniform("DistanceFadeRange").set(DISTANCE_FADE_RANGE);
		runPass(extractEffect, levelTargets[0]);
	}

	private static void runComposite(BloomConfig.Data config, RenderTarget mainTarget, int activeLevels, int baseLevels, float farPlane) {
		float[] weights = computeLevelWeights(config.radius, activeLevels, baseLevels);
		for (int i = 0; i < LEVEL_NAMES.length; i++) {
			TextureTarget level = levelTargets[Math.min(i, activeLevels - 1)];
			compositeEffect.setSampler(LEVEL_NAMES[i] + "Sampler", level::getColorTextureId);
			compositeEffect.safeGetUniform(LEVEL_NAMES[i] + "Size").set((float) level.width, (float) level.height);
			compositeEffect.safeGetUniform("Weight" + i).set(i < activeLevels ? weights[i] : 0.0F);
		}
		compositeEffect.setSampler("DepthSampler", depthCopyTarget::getDepthTextureId);
		compositeEffect.safeGetUniform("Strength").set((float) config.strength);
		compositeEffect.safeGetUniform("MaxDistance").set((float) config.bloomDistance);
		compositeEffect.safeGetUniform("NearPlane").set(DEFAULT_NEAR_PLANE);
		compositeEffect.safeGetUniform("FarPlane").set(farPlane);
		compositeEffect.safeGetUniform("DistanceFadeRange").set(DISTANCE_FADE_RANGE);
		// The composite effect blends additively, so it can draw straight onto the main framebuffer.
		runPass(compositeEffect, mainTarget);
	}

	private static void runPass(EffectInstance effect, RenderTarget output) {
		float width = (float) output.width;
		float height = (float) output.height;
		output.bindWrite(true);
		effect.safeGetUniform("ProjMat").set(new Matrix4f().setOrtho(0.0F, width, 0.0F, height, 0.1F, 1000.0F));
		effect.safeGetUniform("OutSize").set(width, height);
		effect.apply();

		BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
		builder.addVertex(0.0F, 0.0F, 500.0F);
		builder.addVertex(width, 0.0F, 500.0F);
		builder.addVertex(width, height, 500.0F);
		builder.addVertex(0.0F, height, 500.0F);
		BufferUploader.draw(builder.buildOrThrow());

		effect.clear();
	}

	private static boolean shouldSkipForIrisCompatibility() {
		boolean disableForIris = IrisCompat.shouldDisableBloom();
		if (!disableForIris) {
			if (irisCompatibilityDisabled) {
				BloomMod.LOGGER.info("Shine bloom re-enabled: Iris compatibility no longer blocks bloom.");
				irisCompatibilityDisabled = false;
				irisCompatibilityMessage = null;
			}
			return false;
		}

		String message = IrisCompat.disableMessage();
		if (!irisCompatibilityDisabled || !Objects.equals(message, irisCompatibilityMessage)) {
			BloomMod.LOGGER.info(message);
			irisCompatibilityDisabled = true;
			irisCompatibilityMessage = message;
			releaseTargets();
		}
		return true;
	}

	private static boolean ensureEffects() {
		if (extractEffect != null && downsampleEffect != null && compositeEffect != null) {
			return true;
		}
		if (effectsFailed) {
			return false;
		}

		closeEffects();
		Minecraft minecraft = Minecraft.getInstance();
		try {
			extractEffect = new EffectInstance(minecraft.getResourceManager(), EXTRACT_EFFECT);
			downsampleEffect = new EffectInstance(minecraft.getResourceManager(), DOWNSAMPLE_EFFECT);
			compositeEffect = new EffectInstance(minecraft.getResourceManager(), COMPOSITE_EFFECT);
			return true;
		} catch (IOException | RuntimeException e) {
			if (!warnedEffectLoadFailure) {
				BloomMod.LOGGER.warn("Shine bloom shaders could not be loaded; bloom is disabled until resources are reloaded.", e);
				warnedEffectLoadFailure = true;
			}
			closeEffects();
			effectsFailed = true;
			return false;
		}
	}

	private static void ensureTargets(RenderTarget mainTarget, int activeLevels) {
		float scale = 0.5F;
		for (int i = 0; i < activeLevels; i++) {
			int width = getScaledDimension(mainTarget.width, scale);
			int height = getScaledDimension(mainTarget.height, scale);
			TextureTarget target = levelTargets[i];
			if (target == null) {
				target = new TextureTarget(width, height, false, Minecraft.ON_OSX);
				target.setClearColor(0.0F, 0.0F, 0.0F, 0.0F);
				target.setFilterMode(GL11.GL_LINEAR);
				levelTargets[i] = target;
			} else if (target.width != width || target.height != height) {
				target.resize(width, height, Minecraft.ON_OSX);
				target.setFilterMode(GL11.GL_LINEAR);
			}
			scale *= 0.5F;
		}
		for (int i = activeLevels; i < MAX_ACTIVE_LEVELS; i++) {
			if (levelTargets[i] != null) {
				levelTargets[i].destroyBuffers();
				levelTargets[i] = null;
			}
		}

		if (depthCopyTarget == null) {
			depthCopyTarget = new TextureTarget(mainTarget.width, mainTarget.height, true, Minecraft.ON_OSX);
		} else if (depthCopyTarget.width != mainTarget.width || depthCopyTarget.height != mainTarget.height) {
			depthCopyTarget.resize(mainTarget.width, mainTarget.height, Minecraft.ON_OSX);
		}
		matchStencil(mainTarget);
	}

	private static void matchStencil(RenderTarget mainTarget) {
		// Depth blits require identical depth formats; mirror the main target's stencil setup.
		if (mainTarget.isStencilEnabled() && !depthCopyTarget.isStencilEnabled()) {
			depthCopyTarget.enableStencil();
		}
	}

	private static float[] computeLevelWeights(double radius, int activeLevels, int baseLevels) {
		float[] weights = new float[MAX_ACTIVE_LEVELS];
		float radiusNorm = clamp((float) (radius / BloomConfig.MAX_RADIUS), 0.0F, 1.0F);
		float radiusResponse = (float) Math.pow(radiusNorm, RADIUS_RESPONSE_EXPONENT);
		float targetIndex = radiusResponse * Math.max(activeLevels - 1, 0);
		for (int i = 0; i < activeLevels; i++) {
			float distance = i - targetIndex;
			weights[i] = (float) (BASE_LEVEL_FACTORS[i] * Math.exp(-(distance * distance) / WEIGHT_DISTRIBUTION_DENOMINATOR));
		}

		if (activeLevels > baseLevels) {
			float firstExtraNorm = clamp((float) ((radius - FIRST_EXTRA_LEVEL_RADIUS) / (SECOND_EXTRA_LEVEL_RADIUS - FIRST_EXTRA_LEVEL_RADIUS)), 0.0F, 1.0F);
			weights[baseLevels] *= firstExtraNorm;
		}

		if (activeLevels > baseLevels + 1) {
			float secondExtraNorm = clamp((float) ((radius - SECOND_EXTRA_LEVEL_RADIUS) / (BloomConfig.MAX_RADIUS - SECOND_EXTRA_LEVEL_RADIUS)), 0.0F, 1.0F);
			weights[baseLevels + 1] *= secondExtraNorm;
		}

		float total = 0.0F;
		for (float weight : weights) {
			total += weight;
		}
		if (total > UNIFORM_EPSILON) {
			for (int i = 0; i < activeLevels; i++) {
				weights[i] /= total;
			}
		}
		return weights;
	}

	private static void releaseTargets() {
		RenderSystem.recordRenderCall(() -> {
			for (int i = 0; i < levelTargets.length; i++) {
				if (levelTargets[i] != null) {
					levelTargets[i].destroyBuffers();
					levelTargets[i] = null;
				}
			}
			if (depthCopyTarget != null) {
				depthCopyTarget.destroyBuffers();
				depthCopyTarget = null;
			}
			BloomSourceRenderer.reset();
		});
	}

	private static void closeEffects() {
		if (extractEffect != null) {
			extractEffect.close();
			extractEffect = null;
		}
		if (downsampleEffect != null) {
			downsampleEffect.close();
			downsampleEffect = null;
		}
		if (compositeEffect != null) {
			compositeEffect.close();
			compositeEffect = null;
		}
	}

	private static int getBaseLevels(int blurPassCount) {
		int clamped = Math.max(1, Math.min(BloomConfig.MAX_BLUR_PASSES, blurPassCount));
		return Math.min(MAX_ACTIVE_LEVELS - 1, clamped + 1);
	}

	private static int getActiveLevels(int blurPassCount, double radius) {
		int activeLevels = getBaseLevels(blurPassCount);
		if (radius > FIRST_EXTRA_LEVEL_RADIUS) {
			activeLevels++;
		}
		if (radius > SECOND_EXTRA_LEVEL_RADIUS) {
			activeLevels++;
		}
		return Math.min(MAX_ACTIVE_LEVELS, activeLevels);
	}

	private static int getScaledDimension(int mainSize, float scale) {
		return Math.max(1, Math.round(mainSize * scale));
	}

	private static float clamp(float value, float min, float max) {
		return Math.max(min, Math.min(max, value));
	}
}
