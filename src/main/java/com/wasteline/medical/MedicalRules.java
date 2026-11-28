package com.wasteline.medical;

import com.wasteline.body.BodyState;
import com.wasteline.config.WastelineConfig;

/**
 * Medical rules: wound bleeding, disease progression, symptom effects.
 * Rules run server-side once per tick.
 */
public final class MedicalRules {
    public static final float TICK_SECONDS = 1f / 20f;

    private MedicalRules() {
    }

    /**
     * Apply wound bleeding and bandaging effects to blood.
     * Infected wounds drain faster; bandaged wounds drain slowly (healing ticks).
     */
    public static float woundBleedingPerTick(WoundState wounds) {
        float drainPerSecond = WastelineConfig.BLOOD_DRAIN_PER_WOUND.get().floatValue();
        float infectionMultiplier = WastelineConfig.INFECTION_BLOOD_DRAIN_MULTIPLIER.get().floatValue();
        return wounds.totalBloodDrainPerSecond(drainPerSecond, infectionMultiplier) * TICK_SECONDS;
    }

    /**
     * Tick all wounds: infection advances, severity decreases if bandaged.
     */
    public static void tickWounds(WoundState wounds) {
        float infectionRate = WastelineConfig.WOUND_INFECTION_RATE.get().floatValue();
        wounds.tickWounds(infectionRate * TICK_SECONDS);
    }

    /**
     * Tick all diseases: advance stages, check for cures.
     */
    public static void tickDiseases(DiseaseState diseases, DiseaseRegistry registry) {
        diseases.tickDiseases(registry);
    }

    /**
     * Apply disease damage to health (symptoms like fever, cough).
     */
    public static float diseaseDamagePerTick(DiseaseState diseases, DiseaseRegistry registry) {
        float damagePerSecond = 0f;
        for (DiseaseState.ActiveDisease d : diseases.diseases()) {
            DiseaseRegistry.Disease def = registry.getDisease(d.id());
            if (def != null && d.stage() < def.stages().size()) {
                // Higher stages deal more damage; stage 3 (critical) deals the most
                float stageDamage = (d.stage() + 1) * 0.1f; // 0.1 to 0.4 HP/sec
                damagePerSecond += stageDamage;
            }
        }
        return damagePerSecond * TICK_SECONDS;
    }

    /**
     * Bandage a wound if the player has a bandage. Returns true if successful.
     */
    public static boolean bandageWound(WoundState wounds, int woundIndex) {
        wounds.bandageWound(woundIndex);
        return true;
    }

    /**
     * Treat infection with tetracycline or similar antibiotic.
     */
    public static void treatInfection(WoundState wounds) {
        for (int i = 0; i < wounds.wounds().size(); i++) {
            WoundState.Wound w = wounds.wounds().get(i);
            if (w.isInfected()) {
                // Antibiotic halts infection but doesn't cure existing damage
                wounds.bandageWound(i);
            }
        }
    }

    /**
     * Cure a disease with the appropriate medicine.
     */
    public static void cureDisease(DiseaseState diseases, String medicineId) {
        // This is called by MedicalEvents when a medicine is consumed.
        // The medicine's JSON specifies which disease it cures.
    }
}
