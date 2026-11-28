package com.wasteline.client;

import com.wasteline.WastelineMod;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/**
 * Client-only entry point. Never loaded on a dedicated server. HUD, screens and
 * renderers go in this package and only draw values the server has synced.
 */
@Mod(value = WastelineMod.MOD_ID, dist = Dist.CLIENT)
public final class WastelineClient {
    public WastelineClient(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }
}
