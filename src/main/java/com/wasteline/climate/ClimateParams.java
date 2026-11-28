package com.wasteline.climate;

import com.wasteline.config.WastelineConfig;

/** Snapshot of the climate config. */
public record ClimateParams(
        float tempPerBiomeUnit, float tempOffset, float altitudeDropPerBlock, float nightDrop, float rainDrop,
        float shelterBonus, float fireHeat, int fireRadius, float waterDrop, float insulationDegrees,
        float wetSkinPenalty, float comfortTemp, float comfortRange, float heatChangeRate,
        float coldThreshold, float freezingThreshold, float hotThreshold, float coldCatchChancePerMinute,
        float freezingDamage, float coldEnergyDrain, float hotWaterDrain,
        float rainWetRate, float swimWetRate, float dryRate, float fireDryRate, float clothingWearPerDamage) {

    public static ClimateParams fromConfig() {
        return new ClimateParams(
                f(WastelineConfig.TEMP_PER_BIOME_UNIT.get()), f(WastelineConfig.TEMP_OFFSET.get()),
                f(WastelineConfig.ALTITUDE_DROP_PER_BLOCK.get()), f(WastelineConfig.NIGHT_DROP.get()),
                f(WastelineConfig.RAIN_DROP.get()), f(WastelineConfig.SHELTER_BONUS.get()),
                f(WastelineConfig.FIRE_HEAT.get()), WastelineConfig.FIRE_RADIUS.get(),
                f(WastelineConfig.WATER_DROP.get()), f(WastelineConfig.INSULATION_DEGREES.get()),
                f(WastelineConfig.WET_SKIN_PENALTY.get()), f(WastelineConfig.COMFORT_TEMP.get()),
                f(WastelineConfig.COMFORT_RANGE.get()), f(WastelineConfig.HEAT_CHANGE_RATE.get()),
                f(WastelineConfig.COLD_THRESHOLD.get()), f(WastelineConfig.FREEZING_THRESHOLD.get()),
                f(WastelineConfig.HOT_THRESHOLD.get()), f(WastelineConfig.COLD_CATCH_CHANCE_PER_MINUTE.get()),
                f(WastelineConfig.FREEZING_DAMAGE.get()), f(WastelineConfig.COLD_ENERGY_DRAIN.get()),
                f(WastelineConfig.HOT_WATER_DRAIN.get()),
                f(WastelineConfig.RAIN_WET_RATE.get()), f(WastelineConfig.SWIM_WET_RATE.get()),
                f(WastelineConfig.DRY_RATE.get()), f(WastelineConfig.FIRE_DRY_RATE.get()),
                f(WastelineConfig.CLOTHING_WEAR_PER_DAMAGE.get()));
    }

    private static float f(double d) {
        return (float) d;
    }
}
