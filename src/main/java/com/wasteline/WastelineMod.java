package com.wasteline;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;
import com.wasteline.compat.tacz.TaczCompat;
import com.wasteline.config.WastelineConfig;
import com.wasteline.gametest.WastelineGameTests;
import com.wasteline.registry.WastelineAttachments;
import com.wasteline.registry.WastelineBlocks;
import com.wasteline.registry.WastelineEntities;
import com.wasteline.registry.WastelineWorldgen;
import com.wasteline.registry.WastelineItems;

import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;

/**
 * WASTELINE entry point. All game rules run server-side; client code lives in
 * {@code com.wasteline.client} and is never class-loaded on a dedicated server.
 */
@Mod(WastelineMod.MOD_ID)
public final class WastelineMod {
    public static final String MOD_ID = "wasteline";
    public static final Logger LOGGER = LogUtils.getLogger();

    public WastelineMod(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.SERVER, WastelineConfig.SERVER_SPEC);
        WastelineAttachments.register(modEventBus);
        WastelineBlocks.register(modEventBus);
        WastelineItems.register(modEventBus);
        WastelineEntities.register(modEventBus);
        WastelineWorldgen.register(modEventBus);
        WastelineGameTests.register(modEventBus);
        TaczCompat.init();
        LOGGER.info("WASTELINE loaded");
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
