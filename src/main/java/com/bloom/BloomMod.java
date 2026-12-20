package com.bloom;

import com.bloom.client.BloomClient;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(value = BloomMod.MOD_ID, dist = Dist.CLIENT)
public class BloomMod {
	public static final String MOD_ID = "shine";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public BloomMod(IEventBus modEventBus, ModContainer modContainer) {
		BloomClient.init(modEventBus, modContainer);
	}
}
