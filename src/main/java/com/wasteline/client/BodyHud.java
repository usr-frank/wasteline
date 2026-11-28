package com.wasteline.client;

import com.wasteline.WastelineMod;
import com.wasteline.body.BodyState;
import com.wasteline.config.WastelineConfig;
import com.wasteline.climate.ClimateState;
import com.wasteline.gear.Wetness;
import com.wasteline.medical.MedicalState;
import com.wasteline.registry.WastelineAttachments;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * WASTELINE's HUD. Replaces vanilla hearts and hunger with DayZ-style status
 * badges: no numbers, just a colour level and trend arrows, plus a stamina bar.
 * Draws only what the server synced; computes nothing that affects gameplay.
 */
@EventBusSubscriber(modid = WastelineMod.MOD_ID, value = Dist.CLIENT)
public final class BodyHud {
    /** Two badges per side, side by side across the 182-px hotbar width. */
    private static final int BADGE_W = 89;
    private static final int BADGE_H = 11;

    /** Badge colours from healthy to critical (ARGB). */
    private static final int[] LEVEL_COLORS = {0xFFE8E8E8, 0xFFF2D24B, 0xFFF0962E, 0xFFE0402C, 0xFFB01010};
    private static final int BADGE_BG = 0x90101010;

    private BodyHud() {
    }

    @SubscribeEvent
    static void registerLayers(RegisterGuiLayersEvent event) {
        event.replaceLayer(VanillaGuiLayers.PLAYER_HEALTH, (g, d) -> { });
        event.replaceLayer(VanillaGuiLayers.FOOD_LEVEL, (g, d) -> { });
        // Armor would overlap the Blood badge; armor value stays visible in the inventory.
        event.replaceLayer(VanillaGuiLayers.ARMOR_LEVEL, (g, d) -> { });
        // Vanilla air bubbles sit where the Food/Water badges are: lift them above the badges.
        event.wrapLayer(VanillaGuiLayers.AIR_LEVEL, air -> (g, d) -> {
            g.pose().pushMatrix();
            g.pose().translate(0f, -2f * (BADGE_H + 1) - 6f);
            air.render(g, d);
            g.pose().popMatrix();
        });
        event.registerBelowAll(WastelineMod.id("low_blood"), BodyHud::renderLowBlood);
        event.registerAbove(VanillaGuiLayers.HOTBAR, WastelineMod.id("status"), BodyHud::renderStatus);
        event.registerAbove(VanillaGuiLayers.HOTBAR, WastelineMod.id("car"), BodyHud::renderCar);
        event.registerAbove(VanillaGuiLayers.HOTBAR, WastelineMod.id("navigation"), BodyHud::renderNavigation);
        event.registerAboveAll(WastelineMod.id("unconscious"), BodyHud::renderUnconscious);
    }

    private static LocalPlayer survivor() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.options.hideGui || p.isCreative() || p.isSpectator()) {
            return null;
        }
        return p;
    }

    private static void renderStatus(GuiGraphicsExtractor g, DeltaTracker delta) {
        LocalPlayer p = survivor();
        if (p == null) {
            return;
        }
        BodyState s = p.getData(WastelineAttachments.BODY);
        if (!s.isInitialized()) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        int left = g.guiWidth() / 2 - 91;
        int right = g.guiWidth() / 2 + 91;
        int y = g.guiHeight() - 41;

        float maxBlood = WastelineConfig.MAX_BLOOD.get().floatValue();
        float deathBlood = WastelineConfig.BLOOD_DEATH_THRESHOLD.get().floatValue();
        float health = p.getHealth() / Math.max(1f, p.getMaxHealth());
        float blood = (s.blood() - deathBlood) / Math.max(1f, maxBlood - deathBlood);
        float energy = s.energy() / WastelineConfig.MAX_ENERGY.get().floatValue();
        float water = s.water() / WastelineConfig.MAX_WATER.get().floatValue();

        int upper = y - BADGE_H - 1;
        badge(g, font, left, y, "hud.wasteline.health", health, arrows(s.healthRate(), 0.005f, 0.1f, 1f));
        badge(g, font, left, upper, "hud.wasteline.blood", blood, arrows(s.bloodRate(), 0.1f, 5f, 50f));
        badge(g, font, right - BADGE_W, y, "hud.wasteline.energy", energy, arrows(s.energyRate(), 0.05f, 1.5f, 10f));
        badge(g, font, right - BADGE_W, upper, "hud.wasteline.water", water, arrows(s.waterRate(), 0.05f, 1.5f, 10f));

        ClimateState climate = p.getData(WastelineAttachments.CLIMATE);
        int x = renderConditions(g, font, p.getData(WastelineAttachments.MEDICAL), left, upper - 16);
        Wetness wet = Wetness.of(climate.skinWetness());
        if (wet != Wetness.DRY) {
            condition(g, font, Component.translatable(wet.translationKey()), x, upper - 16, 0xFF6EC1E8);
        }
        renderHeat(g, font, climate, right, upper - 16);

        // Stamina: shown only while not full, like a breath bar. The dark part is lost to weight.
        float fullMax = WastelineConfig.MAX_STAMINA.get().floatValue();
        if (s.stamina() < s.maxStamina() - 0.01f || s.maxStamina() < fullMax) {
            int barY = upper - 4;
            int width = 182;
            int capW = Math.round(width * Math.min(1f, s.maxStamina() / fullMax));
            int curW = Math.round(width * Math.min(1f, s.stamina() / fullMax));
            g.fill(left, barY, left + width, barY + 2, 0xA0300000);
            g.fill(left, barY, left + capW, barY + 2, 0xA0202020);
            g.fill(left, barY, left + curW, barY + 2, s.isExhausted() ? 0xFFE0402C : 0xFFE8E8E8);
        }
    }

    /** DayZ-style condition notes: bleeding count, broken leg, sick (once symptoms show). */
    private static int renderConditions(GuiGraphicsExtractor g, Font font, MedicalState m, int x, int y) {
        int bleeding = m.bleedingWounds();
        if (bleeding > 0) {
            x = condition(g, font, Component.translatable("hud.wasteline.bleeding", bleeding), x, y, 0xFFE0402C);
        }
        if (m.fracture() == MedicalState.Fracture.BROKEN) {
            x = condition(g, font, Component.translatable("hud.wasteline.fracture"), x, y, 0xFFF0962E);
        } else if (m.fracture() == MedicalState.Fracture.SPLINTED) {
            x = condition(g, font, Component.translatable("hud.wasteline.splinted"), x, y, 0xFFF2D24B);
        }
        if (m.diseases().stream().anyMatch(d -> d.stage() > 0)) {
            x = condition(g, font, Component.translatable("hud.wasteline.sick"), x, y, 0xFF9CCB5A);
        }
        return x;
    }

    /** Body heat badge, right-aligned: how you feel plus trend arrows. */
    private static void renderHeat(GuiGraphicsExtractor g, Font font, ClimateState c, int right, int y) {
        float heat = c.heat();
        String key;
        int color;
        if (heat <= -0.7f) { key = "hud.wasteline.freezing"; color = 0xFFB8E0FF; }
        else if (heat <= -0.3f) { key = "hud.wasteline.cold"; color = 0xFF7FB8F0; }
        else if (heat >= 0.75f) { key = "hud.wasteline.hot"; color = 0xFFE0402C; }
        else if (heat >= 0.5f) { key = "hud.wasteline.warm"; color = 0xFFF0962E; }
        else { key = "hud.wasteline.comfortable"; color = 0xFFE8E8E8; }
        Component text = Component.translatable(key).append(" " + arrows(c.heatRate(), 0.002f, 0.008f, 0.018f));
        int w = font.width(text) + 6;
        g.fill(right - w, y, right, y + BADGE_H, BADGE_BG);
        g.text(font, text, right - w + 3, y + 2, color, false);
    }

    private static int condition(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int color) {
        int w = font.width(text) + 6;
        g.fill(x, y, x + w, y + BADGE_H, BADGE_BG);
        g.text(font, text, x + 3, y + 2, color, false);
        return x + w + 2;
    }

    private static void badge(GuiGraphicsExtractor g, Font font, int x, int y, String key, float fraction, String arrows) {
        int level = fraction >= 0.8f ? 0 : fraction >= 0.6f ? 1 : fraction >= 0.4f ? 2 : fraction >= 0.2f ? 3 : 4;
        int color = LEVEL_COLORS[level];
        if (level == 4 && (System.currentTimeMillis() / 400) % 2 == 0) {
            color = 0xFF600000; // critical: blink
        }
        g.fill(x, y, x + BADGE_W, y + BADGE_H, BADGE_BG);
        g.fill(x, y, x + 3, y + BADGE_H, color);
        g.text(font, Component.translatable(key), x + 5, y + 2, color, false);
        if (!arrows.isEmpty()) {
            g.text(font, arrows, x + BADGE_W - font.width(arrows) - 2, y + 2, color, false);
        }
    }

    /** DayZ-style trend: up to three arrows by how fast a stat changes. */
    private static String arrows(float rate, float one, float two, float three) {
        float r = Math.abs(rate);
        int n = r >= three ? 3 : r >= two ? 2 : r >= one ? 1 : 0;
        return (rate >= 0 ? "↑" : "↓").repeat(n);
    }

    /** Compass heading, GPS position and radio channel for whatever is in the hands. */
    private static void renderNavigation(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.options.hideGui) {
            return;
        }
        java.util.List<Component> lines = new java.util.ArrayList<>();
        boolean gps = holding(p, com.wasteline.registry.WastelineItems.GPS.get());
        if (gps || holding(p, com.wasteline.registry.WastelineItems.FIELD_COMPASS.get())) {
            int bearing = com.wasteline.navigation.NavRules.bearing(p.getYRot());
            lines.add(Component.translatable("hud.wasteline.heading", bearing, com.wasteline.navigation.NavRules.cardinal(bearing)));
        }
        if (gps) {
            lines.add(Component.translatable("hud.wasteline.gps", p.getBlockX(), p.getBlockZ()));
        }
        int channel = com.wasteline.navigation.NavigationEvents.transmitChannel(p);
        if (channel > 0) {
            lines.add(Component.translatable("hud.wasteline.radio", channel));
        }
        Font font = mc.font;
        int x = g.guiWidth() / 2 + 91;
        int y = g.guiHeight() - 82; // above the condition and heat row (guiHeight - 69)
        for (Component line : lines) {
            int w = font.width(line) + 6;
            g.fill(x - w, y, x, y + BADGE_H, BADGE_BG);
            g.text(font, line, x - w + 3, y + 2, 0xFFE8E8E8, false);
            y -= BADGE_H + 1;
        }
    }

    private static boolean holding(LocalPlayer p, net.minecraft.world.item.Item item) {
        return p.getMainHandItem().is(item) || p.getOffhandItem().is(item);
    }

    /** Speed and fuel while driving, above the left badges. */
    private static void renderCar(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui
                || !(mc.player.getVehicle() instanceof com.wasteline.vehicle.Car car)) {
            return;
        }
        Font font = mc.font;
        int kmh = Math.round(Math.abs(car.speed()) * 20f * 3.6f);
        Component text = car.ready()
                ? Component.translatable("hud.wasteline.car", kmh, Math.round(car.fuel()))
                : Component.translatable("hud.wasteline.car_dead", Math.round(car.fuel()));
        int x = g.guiWidth() / 2 - 91;
        int y = g.guiHeight() - 82; // above the condition and heat row (guiHeight - 69)
        g.fill(x, y, x + font.width(text) + 6, y + BADGE_H, BADGE_BG);
        g.text(font, text, x + 3, y + 2, car.ready() ? 0xFFE8E8E8 : 0xFFE0402C, false);
    }

    private static void renderLowBlood(GuiGraphicsExtractor g, DeltaTracker delta) {
        LocalPlayer p = survivor();
        if (p == null) {
            return;
        }
        BodyState s = p.getData(WastelineAttachments.BODY);
        float maxBlood = WastelineConfig.MAX_BLOOD.get().floatValue();
        float deathBlood = WastelineConfig.BLOOD_DEATH_THRESHOLD.get().floatValue();
        float lost = 1f - (s.blood() - deathBlood) / Math.max(1f, maxBlood - deathBlood);
        if (!s.isInitialized() || lost <= 0.2f) {
            return;
        }
        int alpha = Math.round(Math.min(1f, (lost - 0.2f) / 0.8f) * 150f);
        g.fill(0, 0, g.guiWidth(), g.guiHeight(), (alpha << 24) | 0x5A5A5A);
    }

    private static void renderUnconscious(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || !p.getData(WastelineAttachments.BODY).isUnconscious()) {
            return;
        }
        g.fill(0, 0, g.guiWidth(), g.guiHeight(), 0xFF000000);
        g.centeredText(mc.font, Component.translatable("hud.wasteline.unconscious"),
                g.guiWidth() / 2, g.guiHeight() / 2 - 4, 0xFF8A8A8A);
    }
}
