package com.bloom.client;

import com.bloom.BloomMod;
import com.bloom.client.config.BloomConfig;
import com.bloom.client.config.BloomConfigScreen;
import com.bloom.client.render.BloomPostProcessor;
import com.bloom.client.render.BloomSourceRenderer;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

public final class BloomClient {
	public static final KeyMapping TOGGLE_BLOOM_KEY = new KeyMapping(
		"key.shine.toggle",
		InputConstants.Type.KEYSYM,
		GLFW.GLFW_KEY_B,
		"key.category.shine.main"
	);

	private BloomClient() {
	}

	public static void init(IEventBus modEventBus, ModContainer modContainer) {
		BloomConfig.load();

		modEventBus.addListener(RegisterKeyMappingsEvent.class, event -> event.register(TOGGLE_BLOOM_KEY));
		modEventBus.addListener(RegisterShadersEvent.class, BloomSourceRenderer::registerShaders);
		modEventBus.addListener(RegisterClientReloadListenersEvent.class, event ->
			event.registerReloadListener((ResourceManagerReloadListener) resourceManager -> BloomPostProcessor.onResourcesReloaded())
		);

		modContainer.registerExtensionPoint(IConfigScreenFactory.class, (container, parent) -> BloomConfigScreen.create(parent));

		NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> {
			while (TOGGLE_BLOOM_KEY.consumeClick()) {
				boolean enabled = BloomPostProcessor.toggleFromKeybind();
				BloomMod.LOGGER.info("Shine post-processing {}", enabled ? "enabled" : "disabled");
			}
		});
	}
}
