package com.wasteline.body;

import com.wasteline.config.WastelineConfig;

/**
 * Snapshot of the body rules' numbers. Production code uses {@link #fromConfig()};
 * GameTests can build their own to test the rules with known values.
 */
public record BodyParams(
        float maxBlood, float bloodDeathThreshold, float bloodPerDamage, float bloodRegen, float bloodRegenMinStat,
        float shockPerDamage, float shockRecovery, float shockRecoveryUnconscious, float shockKnockout, float shockWake,
        int unconsciousMinTicks, int unconsciousMaxTicks,
        float maxEnergy, float maxWater, float startEnergy, float startWater,
        float energyDrain, float waterDrain, float sprintDrainMultiplier, float starvationDamage,
        float healthRegen, float healthRegenMinStat,
        float stomachCapacity, float digestion, float vomitEnergyLoss, float vomitWaterLoss,
        float maxStamina, float minMaxStamina, float freeCarryKg, float penaltyPerKg,
        float sprintCost, float jumpCost, float staminaRegen, float sprintResumeStamina,
        int syncIntervalTicks) {

    public static BodyParams fromConfig() {
        return new BodyParams(
                f(WastelineConfig.MAX_BLOOD.get()), f(WastelineConfig.BLOOD_DEATH_THRESHOLD.get()),
                f(WastelineConfig.BLOOD_PER_DAMAGE.get()), f(WastelineConfig.BLOOD_REGEN.get()),
                f(WastelineConfig.BLOOD_REGEN_MIN_STAT.get()),
                f(WastelineConfig.SHOCK_PER_DAMAGE.get()), f(WastelineConfig.SHOCK_RECOVERY.get()),
                f(WastelineConfig.SHOCK_RECOVERY_UNCONSCIOUS.get()), f(WastelineConfig.SHOCK_KNOCKOUT.get()),
                f(WastelineConfig.SHOCK_WAKE.get()),
                WastelineConfig.UNCONSCIOUS_MIN_SECONDS.get() * 20, WastelineConfig.UNCONSCIOUS_MAX_SECONDS.get() * 20,
                f(WastelineConfig.MAX_ENERGY.get()), f(WastelineConfig.MAX_WATER.get()),
                f(WastelineConfig.START_ENERGY.get()), f(WastelineConfig.START_WATER.get()),
                f(WastelineConfig.ENERGY_DRAIN.get()), f(WastelineConfig.WATER_DRAIN.get()),
                f(WastelineConfig.SPRINT_DRAIN_MULTIPLIER.get()), f(WastelineConfig.STARVATION_DAMAGE.get()),
                f(WastelineConfig.HEALTH_REGEN.get()), f(WastelineConfig.HEALTH_REGEN_MIN_STAT.get()),
                f(WastelineConfig.STOMACH_CAPACITY.get()), f(WastelineConfig.DIGESTION.get()),
                f(WastelineConfig.VOMIT_ENERGY_LOSS.get()), f(WastelineConfig.VOMIT_WATER_LOSS.get()),
                f(WastelineConfig.MAX_STAMINA.get()), f(WastelineConfig.MIN_MAX_STAMINA.get()),
                f(WastelineConfig.FREE_CARRY_KG.get()), f(WastelineConfig.PENALTY_PER_KG.get()),
                f(WastelineConfig.SPRINT_COST.get()), f(WastelineConfig.JUMP_COST.get()),
                f(WastelineConfig.STAMINA_REGEN.get()), f(WastelineConfig.SPRINT_RESUME_STAMINA.get()),
                WastelineConfig.SYNC_INTERVAL_TICKS.get());
    }

    private static float f(double d) {
        return (float) d;
    }
}
