package com.wasteline.client;

import java.util.List;

import com.wasteline.WastelineMod;
import com.wasteline.hazard.GasRules;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

/** Draws gas: green fog particles inside active zones, and a HUD warning near or inside one. */
@EventBusSubscriber(modid = WastelineMod.MOD_ID, value = Dist.CLIENT)
public final class GasClient {
    private static final DustParticleOptions GAS = new DustParticleOptions(0x7A9A3A, 2.5f);
    private static volatile List<GasRules.Zone> zones = List.of();

    private GasClient() {
    }

    static void setZones(List<GasRules.Zone> z) {
        zones = List.copyOf(z);
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || mc.isPaused() || zones.isEmpty()) {
            return;
        }
        long now = mc.level.getGameTime();
        RandomSource r = p.getRandom();
        for (int i = 0; i < 12; i++) {
            double x = p.getX() + (r.nextDouble() - 0.5) * 24;
            double z = p.getZ() + (r.nextDouble() - 0.5) * 24;
            if (GasRules.inGas(zones, x, z, now)) {
                double y = p.getY() + r.nextDouble() * 4 - 0.5;
                mc.level.addParticle(GAS, x, y, z, 0, 0.005, 0);
            }
        }
    }

    @SubscribeEvent
    static void registerLayer(RegisterGuiLayersEvent event) {
        event.registerAboveAll(WastelineMod.id("gas_warning"), GasClient::renderWarning);
    }

    private static void renderWarning(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || mc.options.hideGui || zones.isEmpty()) {
            return;
        }
        long now = mc.level.getGameTime();
        String key = null;
        int color = 0xFF9CCB5A;
        for (GasRules.Zone z : zones) {
            boolean near = new GasRules.Zone(z.x(), z.z(), z.radius() + 24, z.startsAt(), z.endsAt()).contains(p.getX(), p.getZ());
            if (z.phase(now) == GasRules.Phase.ACTIVE && z.contains(p.getX(), p.getZ())) {
                key = "hud.wasteline.in_gas";
                color = 0xFFC8E040;
                break;
            }
            if (near) {
                key = z.phase(now) == GasRules.Phase.WARNING ? "hud.wasteline.gas_warning" : "hud.wasteline.gas_near";
            }
        }
        if (key != null) {
            g.centeredText(mc.font, Component.translatable(key), g.guiWidth() / 2, 24, color);
        }
    }
}
