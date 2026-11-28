package com.wasteline.gear;

import com.wasteline.registry.WastelineItems;

import net.minecraft.world.item.ItemStack;

/** Wetness levels, 0 (dry) to 1 (drenched), and what each does to insulation. */
public enum Wetness {
    DRY(0f, 1.0f),
    DAMP(0.05f, 0.9f),
    WET(0.25f, 0.5f),
    SOAKED(0.5f, 0.1f),
    DRENCHED(0.8f, -0.15f);

    public final float min;
    /** Share of a piece's insulation that still works; drenched clothing makes you colder. */
    public final float insulationMultiplier;

    Wetness(float min, float insulationMultiplier) {
        this.min = min;
        this.insulationMultiplier = insulationMultiplier;
    }

    public static Wetness of(float wetness) {
        Wetness result = DRY;
        for (Wetness w : values()) {
            if (wetness >= w.min) {
                result = w;
            }
        }
        return result;
    }

    public static float get(ItemStack stack) {
        return stack.getOrDefault(WastelineItems.WETNESS.get(), 0f);
    }

    /** Stores wetness, removing the component entirely when dry so dry items stack normally. */
    public static void set(ItemStack stack, float wetness) {
        float w = Math.clamp(wetness, 0f, 1f);
        if (w < 0.001f) {
            stack.remove(WastelineItems.WETNESS.get());
        } else {
            stack.set(WastelineItems.WETNESS.get(), w);
        }
    }

    public String translationKey() {
        return "wetness.wasteline." + name().toLowerCase(java.util.Locale.ROOT);
    }
}
