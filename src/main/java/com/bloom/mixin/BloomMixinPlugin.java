package com.bloom.mixin;

import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

public final class BloomMixinPlugin implements IMixinConfigPlugin {
	private boolean sodiumLoaded;

	@Override
	public void onLoad(String mixinPackage) {
		LoadingModList modList = LoadingModList.get();
		this.sodiumLoaded = modList != null && modList.getModFileById("sodium") != null;
	}

	@Override
	public String getRefMapperConfig() {
		return null;
	}

	@Override
	public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
		if (mixinClassName.contains(".sodium.")) {
			return this.sodiumLoaded;
		}
		if (mixinClassName.endsWith(".vanilla.LevelRendererSectionLayerMixin")) {
			// Sodium replaces vanilla section rendering; its own mixins capture the bloom source instead.
			return !this.sodiumLoaded;
		}
		return true;
	}

	@Override
	public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
	}

	@Override
	public List<String> getMixins() {
		return null;
	}

	@Override
	public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
	}

	@Override
	public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
	}
}
