package com.wasteline.medical;

import java.util.List;

import com.wasteline.config.WastelineConfig;

/** Snapshot of the medical config. Production uses {@link #fromConfig()}; tests may build their own. */
public record MedicalParams(
        float woundChanceBase, float woundChancePerDamage, int maxWounds, float bleedRate, int bandagedHealTicks,
        float infectionChanceOpen, float infectionChanceRag, float infectionChanceBandage,
        float fractureMinFall, float fractureChancePerBlock, int splintedHealTicks,
        float fractureSpeedPenalty, float splintedSpeedPenalty,
        float diseaseCatchMultiplier, float vitaminCatchMultiplier, float wetColdChancePerMinute,
        float bloodBagAmount, float hemolyticBloodLoss, float hemolyticShock,
        List<? extends String> bloodTypeWeights) {

    public static MedicalParams fromConfig() {
        return new MedicalParams(
                f(WastelineConfig.WOUND_CHANCE_BASE.get()), f(WastelineConfig.WOUND_CHANCE_PER_DAMAGE.get()),
                WastelineConfig.MAX_WOUNDS.get(), f(WastelineConfig.BLEED_RATE.get()),
                WastelineConfig.BANDAGED_WOUND_HEAL_SECONDS.get() * 20,
                f(WastelineConfig.INFECTION_CHANCE_OPEN.get()), f(WastelineConfig.INFECTION_CHANCE_RAG.get()),
                f(WastelineConfig.INFECTION_CHANCE_BANDAGE.get()),
                f(WastelineConfig.FRACTURE_MIN_FALL.get()), f(WastelineConfig.FRACTURE_CHANCE_PER_BLOCK.get()),
                WastelineConfig.SPLINTED_FRACTURE_HEAL_SECONDS.get() * 20,
                f(WastelineConfig.FRACTURE_SPEED_PENALTY.get()), f(WastelineConfig.SPLINTED_SPEED_PENALTY.get()),
                f(WastelineConfig.DISEASE_CATCH_MULTIPLIER.get()), f(WastelineConfig.VITAMIN_CATCH_MULTIPLIER.get()),
                f(WastelineConfig.WET_COLD_CHANCE_PER_MINUTE.get()),
                f(WastelineConfig.BLOOD_BAG_AMOUNT.get()), f(WastelineConfig.HEMOLYTIC_BLOOD_LOSS.get()),
                f(WastelineConfig.HEMOLYTIC_SHOCK.get()),
                WastelineConfig.BLOOD_TYPE_WEIGHTS.get());
    }

    private static float f(double d) {
        return (float) d;
    }
}
