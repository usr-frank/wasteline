package com.wasteline.config;

import java.util.List;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Server config (per world, synced to clients). Every tunable rate and threshold
 * in WASTELINE belongs here or in datapack JSON, never hard-coded.
 *
 * <p>Units: blood, energy and water are points; shock is 0-100; health is vanilla
 * health points (20 = full); rates are per second unless the key says otherwise.
 */
public final class WastelineConfig {
    /** Bump when a config key is renamed or its meaning changes, and add a migration. */
    public static final int CURRENT_CONFIG_VERSION = 2;

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.IntValue CONFIG_VERSION = BUILDER
            .comment("Config format version. Do not edit; used to migrate old configs.")
            .defineInRange("configVersion", CURRENT_CONFIG_VERSION, 1, Integer.MAX_VALUE);

    // ---------------------------------------------------------------- body
    static { BUILDER.comment("Body stats: blood, shock, energy, water, stomach, health regeneration.").push("body"); }

    public static final ModConfigSpec.DoubleValue MAX_BLOOD = BUILDER
            .comment("Maximum (and starting) blood.")
            .defineInRange("maxBlood", 5000.0, 1.0, 100000.0);
    public static final ModConfigSpec.DoubleValue BLOOD_DEATH_THRESHOLD = BUILDER
            .comment("The survivor dies when blood falls below this.")
            .defineInRange("bloodDeathThreshold", 2500.0, 0.0, 100000.0);
    public static final ModConfigSpec.DoubleValue BLOOD_PER_DAMAGE = BUILDER
            .comment("Blood lost per point of vanilla damage taken.")
            .defineInRange("bloodPerDamage", 50.0, 0.0, 10000.0);
    public static final ModConfigSpec.DoubleValue BLOOD_REGEN = BUILDER
            .comment("Blood regained per second while energy and water are at or above bloodRegenMinStat.")
            .defineInRange("bloodRegen", 1.0, 0.0, 1000.0);
    public static final ModConfigSpec.DoubleValue BLOOD_REGEN_MIN_STAT = BUILDER
            .comment("Energy and water both need to be at least this for blood to regenerate.")
            .defineInRange("bloodRegenMinStat", 2000.0, 0.0, 100000.0);

    public static final ModConfigSpec.DoubleValue SHOCK_PER_DAMAGE = BUILDER
            .comment("Shock added per point of vanilla damage taken.")
            .defineInRange("shockPerDamage", 4.0, 0.0, 100.0);
    public static final ModConfigSpec.DoubleValue SHOCK_RECOVERY = BUILDER
            .comment("Shock removed per second while awake.")
            .defineInRange("shockRecovery", 1.5, 0.0, 100.0);
    public static final ModConfigSpec.DoubleValue SHOCK_RECOVERY_UNCONSCIOUS = BUILDER
            .comment("Shock removed per second while unconscious.")
            .defineInRange("shockRecoveryUnconscious", 3.0, 0.0, 100.0);
    public static final ModConfigSpec.DoubleValue SHOCK_KNOCKOUT = BUILDER
            .comment("Shock at or above this knocks the survivor unconscious.")
            .defineInRange("shockKnockout", 100.0, 1.0, 100.0);
    public static final ModConfigSpec.DoubleValue SHOCK_WAKE = BUILDER
            .comment("An unconscious survivor wakes once shock is at or below this (and the minimum time has passed).")
            .defineInRange("shockWake", 50.0, 0.0, 100.0);
    public static final ModConfigSpec.IntValue UNCONSCIOUS_MIN_SECONDS = BUILDER
            .comment("Minimum time unconscious.")
            .defineInRange("unconsciousMinSeconds", 15, 0, 600);
    public static final ModConfigSpec.IntValue UNCONSCIOUS_MAX_SECONDS = BUILDER
            .comment("Maximum time unconscious; the survivor always wakes after this.")
            .defineInRange("unconsciousMaxSeconds", 60, 1, 3600);

    public static final ModConfigSpec.DoubleValue MAX_ENERGY = BUILDER
            .comment("Maximum energy.")
            .defineInRange("maxEnergy", 5000.0, 1.0, 100000.0);
    public static final ModConfigSpec.DoubleValue MAX_WATER = BUILDER
            .comment("Maximum water.")
            .defineInRange("maxWater", 5000.0, 1.0, 100000.0);
    public static final ModConfigSpec.DoubleValue START_ENERGY = BUILDER
            .comment("Energy of a fresh survivor.")
            .defineInRange("startEnergy", 600.0, 0.0, 100000.0);
    public static final ModConfigSpec.DoubleValue START_WATER = BUILDER
            .comment("Water of a fresh survivor.")
            .defineInRange("startWater", 600.0, 0.0, 100000.0);
    public static final ModConfigSpec.DoubleValue ENERGY_DRAIN = BUILDER
            .comment("Energy used per second at rest.")
            .defineInRange("energyDrain", 0.4, 0.0, 1000.0);
    public static final ModConfigSpec.DoubleValue WATER_DRAIN = BUILDER
            .comment("Water used per second at rest.")
            .defineInRange("waterDrain", 0.6, 0.0, 1000.0);
    public static final ModConfigSpec.DoubleValue SPRINT_DRAIN_MULTIPLIER = BUILDER
            .comment("Energy and water drain is multiplied by this while sprinting.")
            .defineInRange("sprintDrainMultiplier", 3.0, 1.0, 100.0);
    public static final ModConfigSpec.DoubleValue STARVATION_DAMAGE = BUILDER
            .comment("Health lost per second while energy or water is empty.")
            .defineInRange("starvationDamage", 0.05, 0.0, 20.0);

    public static final ModConfigSpec.DoubleValue HEALTH_REGEN = BUILDER
            .comment("Health regained per second while energy and water are at or above healthRegenMinStat.")
            .defineInRange("healthRegen", 0.02, 0.0, 20.0);
    public static final ModConfigSpec.DoubleValue HEALTH_REGEN_MIN_STAT = BUILDER
            .comment("Energy and water both need to be at least this for health to regenerate.")
            .defineInRange("healthRegenMinStat", 3000.0, 0.0, 100000.0);

    public static final ModConfigSpec.DoubleValue STOMACH_CAPACITY = BUILDER
            .comment("Stomach volume in millilitres. Going over this makes the survivor vomit.")
            .defineInRange("stomachCapacity", 2000.0, 1.0, 100000.0);
    public static final ModConfigSpec.DoubleValue DIGESTION = BUILDER
            .comment("Stomach volume digested per second (millilitres).")
            .defineInRange("digestion", 2.0, 0.0, 1000.0);
    public static final ModConfigSpec.DoubleValue VOMIT_ENERGY_LOSS = BUILDER
            .comment("Energy lost when vomiting.")
            .defineInRange("vomitEnergyLoss", 500.0, 0.0, 100000.0);
    public static final ModConfigSpec.DoubleValue VOMIT_WATER_LOSS = BUILDER
            .comment("Water lost when vomiting.")
            .defineInRange("vomitWaterLoss", 800.0, 0.0, 100000.0);

    public static final ModConfigSpec.DoubleValue ENERGY_PER_NUTRITION = BUILDER
            .comment("For foods not in the wasteline:nutrition data map: energy per point of vanilla nutrition.")
            .defineInRange("energyPerNutrition", 150.0, 0.0, 10000.0);
    public static final ModConfigSpec.DoubleValue VOLUME_PER_NUTRITION = BUILDER
            .comment("For foods not in the wasteline:nutrition data map: stomach volume (ml) per point of vanilla nutrition.")
            .defineInRange("volumePerNutrition", 60.0, 0.0, 10000.0);

    public static final ModConfigSpec.IntValue SYNC_INTERVAL_TICKS = BUILDER
            .comment("How often body stats are sent to the owning player, in ticks (20 = 1 second).")
            .defineInRange("syncIntervalTicks", 10, 1, 200);

    static { BUILDER.pop(); }

    // ------------------------------------------------------------- stamina
    static { BUILDER.comment("Stamina and carry weight.").push("stamina"); }

    public static final ModConfigSpec.DoubleValue MAX_STAMINA = BUILDER
            .comment("Maximum stamina with a light load.")
            .defineInRange("maxStamina", 100.0, 1.0, 10000.0);
    public static final ModConfigSpec.DoubleValue MIN_MAX_STAMINA = BUILDER
            .comment("Maximum stamina never drops below this, however heavy the load.")
            .defineInRange("minMaxStamina", 10.0, 0.0, 10000.0);
    public static final ModConfigSpec.DoubleValue FREE_CARRY_KG = BUILDER
            .comment("Carried weight (kg) with no stamina penalty.")
            .defineInRange("freeCarryKg", 6.0, 0.0, 1000.0);
    public static final ModConfigSpec.DoubleValue PENALTY_PER_KG = BUILDER
            .comment("Maximum stamina lost per kg above freeCarryKg.")
            .defineInRange("penaltyPerKg", 1.75, 0.0, 1000.0);
    public static final ModConfigSpec.DoubleValue SPRINT_COST = BUILDER
            .comment("Stamina used per second while sprinting.")
            .defineInRange("sprintCost", 6.0, 0.0, 1000.0);
    public static final ModConfigSpec.DoubleValue JUMP_COST = BUILDER
            .comment("Stamina used per jump.")
            .defineInRange("jumpCost", 8.0, 0.0, 1000.0);
    public static final ModConfigSpec.DoubleValue STAMINA_REGEN = BUILDER
            .comment("Stamina regained per second while not sprinting.")
            .defineInRange("staminaRegen", 8.0, 0.0, 1000.0);
    public static final ModConfigSpec.DoubleValue SPRINT_RESUME_STAMINA = BUILDER
            .comment("After running out, stamina must recover to this before sprinting is allowed again.")
            .defineInRange("sprintResumeStamina", 20.0, 0.0, 10000.0);
    public static final ModConfigSpec.IntValue DEFAULT_ITEM_GRAMS = BUILDER
            .comment("Weight in grams of one item that has no entry in the wasteline:item_weight data map.")
            .defineInRange("defaultItemGrams", 100, 0, 1000000);

    static { BUILDER.pop(); }

    // ----------------------------------------------------------- lifecycle
    static { BUILDER.comment("Death, respawn and logout.").push("lifecycle"); }

    public static final ModConfigSpec.BooleanValue FORCE_DROP_ON_DEATH = BUILDER
            .comment("Drop everything on death even if the keepInventory game rule is on.")
            .define("forceDropOnDeath", true);
    public static final ModConfigSpec.BooleanValue DISABLE_BED_SPAWN = BUILDER
            .comment("Beds and respawn anchors no longer set a respawn point.")
            .define("disableBedSpawn", true);
    public static final ModConfigSpec.ConfigValue<List<? extends String>> SPAWN_AREAS = BUILDER
            .comment("Fresh-spawn areas as \"x,z,radius\" in the overworld. One is picked at random.",
                    "Leave empty to search for beaches around the world spawn instead.")
            .defineListAllowEmpty("spawnAreas", List.of(), () -> "0,0,64", WastelineConfig::isSpawnArea);
    public static final ModConfigSpec.IntValue BEACH_SEARCH_RADIUS = BUILDER
            .comment("When spawnAreas is empty: how far (blocks) from world spawn to look for beaches.")
            .defineInRange("beachSearchRadius", 1500, 64, 30000);
    public static final ModConfigSpec.IntValue BEACH_SEARCH_ATTEMPTS = BUILDER
            .comment("When spawnAreas is empty: random spots tried before falling back to world spawn.")
            .defineInRange("beachSearchAttempts", 48, 1, 1000);
    public static final ModConfigSpec.IntValue LOGOUT_BODY_SECONDS = BUILDER
            .comment("How long a logged-out survivor's body stays in the world (0 = disabled).")
            .defineInRange("logoutBodySeconds", 15, 0, 600);

    static { BUILDER.pop(); }

    // ------------------------------------------------------------ medical
    static { BUILDER.comment("Wounds, diseases and medicine.").push("medical"); }

    public static final ModConfigSpec.DoubleValue BLOOD_DRAIN_PER_WOUND = BUILDER
            .comment("Blood drained per second per wound at 100% severity (before infection multiplier).")
            .defineInRange("bloodDrainPerWound", 2.0, 0.0, 100.0);
    public static final ModConfigSpec.DoubleValue INFECTION_BLOOD_DRAIN_MULTIPLIER = BUILDER
            .comment("Infected wounds drain this many times faster.")
            .defineInRange("infectionBloodDrainMultiplier", 2.0, 1.0, 10.0);
    public static final ModConfigSpec.DoubleValue WOUND_INFECTION_RATE = BUILDER
            .comment("How quickly wounds become infected (ticks per second, unbandaged only).")
            .defineInRange("woundInfectionRate", 1.0, 0.0, 100.0);
    public static final ModConfigSpec.IntValue WOUND_INFECTION_MIN_TICKS = BUILDER
            .comment("Ticks before an unbandaged wound starts to show infection symptoms.")
            .defineInRange("woundInfectionMinTicks", 1200, 0, 100000);

    static { BUILDER.pop(); }

    public static final ModConfigSpec SERVER_SPEC = BUILDER.build();

    private WastelineConfig() {
    }

    private static boolean isSpawnArea(Object o) {
        if (!(o instanceof String s)) {
            return false;
        }
        String[] p = s.split(",");
        if (p.length != 3) {
            return false;
        }
        try {
            Integer.parseInt(p[0].trim());
            Integer.parseInt(p[1].trim());
            return Integer.parseInt(p[2].trim()) >= 0;
        } catch (NumberFormatException e) {
            return false;
        }
    }
}
