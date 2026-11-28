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
    public static final int CURRENT_CONFIG_VERSION = 1;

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
    public static final ModConfigSpec.DoubleValue WATER_PER_NUTRITION = BUILDER
            .comment("For foods not in the wasteline:nutrition data map: water per point of vanilla nutrition (food is partly water).")
            .defineInRange("waterPerNutrition", 25.0, 0.0, 10000.0);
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

    public static final ModConfigSpec.DoubleValue WOUND_CHANCE_BASE = BUILDER
            .comment("Chance that a hit from a #wasteline:causes_wounds damage type opens a bleeding wound.")
            .defineInRange("woundChanceBase", 0.15, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue WOUND_CHANCE_PER_DAMAGE = BUILDER
            .comment("Extra wound chance per point of damage taken (after armor).")
            .defineInRange("woundChancePerDamage", 0.08, 0.0, 1.0);
    public static final ModConfigSpec.IntValue MAX_WOUNDS = BUILDER
            .comment("Most open wounds a survivor can have at once.")
            .defineInRange("maxWounds", 8, 1, 64);
    public static final ModConfigSpec.DoubleValue BLEED_RATE = BUILDER
            .comment("Blood lost per second per unbandaged wound.")
            .defineInRange("bleedRate", 4.0, 0.0, 1000.0);
    public static final ModConfigSpec.IntValue BANDAGED_WOUND_HEAL_SECONDS = BUILDER
            .comment("A bandaged wound closes after this long.")
            .defineInRange("bandagedWoundHealSeconds", 300, 1, 100000);
    public static final ModConfigSpec.DoubleValue INFECTION_CHANCE_OPEN = BUILDER
            .comment("Per-minute chance that an open, undisinfected wound causes wound infection.")
            .defineInRange("infectionChanceOpen", 0.05, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue INFECTION_CHANCE_RAG = BUILDER
            .comment("Per-minute chance for a wound bandaged with a dirty rag (not disinfected).")
            .defineInRange("infectionChanceRag", 0.08, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue INFECTION_CHANCE_BANDAGE = BUILDER
            .comment("Per-minute chance for a wound under a clean bandage (not disinfected).")
            .defineInRange("infectionChanceBandage", 0.01, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue FRACTURE_MIN_FALL = BUILDER
            .comment("Falls shorter than this (blocks) never break a leg.")
            .defineInRange("fractureMinFall", 4.5, 0.0, 256.0);
    public static final ModConfigSpec.DoubleValue FRACTURE_CHANCE_PER_BLOCK = BUILDER
            .comment("Fracture chance per block fallen beyond fractureMinFall.")
            .defineInRange("fractureChancePerBlock", 0.25, 0.0, 1.0);
    public static final ModConfigSpec.IntValue SPLINTED_FRACTURE_HEAL_SECONDS = BUILDER
            .comment("A splinted fracture heals after this long.")
            .defineInRange("splintedFractureHealSeconds", 600, 1, 100000);
    public static final ModConfigSpec.DoubleValue FRACTURE_SPEED_PENALTY = BUILDER
            .comment("Movement speed lost with an unsplinted broken leg (0.4 = 40% slower).")
            .defineInRange("fractureSpeedPenalty", 0.4, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue SPLINTED_SPEED_PENALTY = BUILDER
            .comment("Movement speed lost with a splinted broken leg.")
            .defineInRange("splintedSpeedPenalty", 0.15, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue DISEASE_CATCH_MULTIPLIER = BUILDER
            .comment("Multiplies every chance of catching a disease (0 turns diseases off).")
            .defineInRange("diseaseCatchMultiplier", 1.0, 0.0, 10.0);
    public static final ModConfigSpec.DoubleValue VITAMIN_CATCH_MULTIPLIER = BUILDER
            .comment("While multivitamins are active, catch chances are multiplied by this.")
            .defineInRange("vitaminCatchMultiplier", 0.4, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue BLOOD_BAG_AMOUNT = BUILDER
            .comment("Blood drawn into a blood bag, and given by a transfusion.")
            .defineInRange("bloodBagAmount", 500.0, 0.0, 100000.0);
    public static final ModConfigSpec.DoubleValue HEMOLYTIC_BLOOD_LOSS = BUILDER
            .comment("Blood lost in a hemolytic reaction (wrong blood type).")
            .defineInRange("hemolyticBloodLoss", 800.0, 0.0, 100000.0);
    public static final ModConfigSpec.DoubleValue HEMOLYTIC_SHOCK = BUILDER
            .comment("Shock added by a hemolytic reaction.")
            .defineInRange("hemolyticShock", 60.0, 0.0, 100.0);
    public static final ModConfigSpec.ConfigValue<List<? extends String>> BLOOD_TYPE_WEIGHTS = BUILDER
            .comment("How common each blood type is for new survivors, as \"TYPE:weight\".")
            .defineListAllowEmpty("bloodTypeWeights",
                    List.of("O+:37", "A+:36", "B+:9", "AB+:3", "O-:7", "A-:6", "B-:2", "AB-:1"),
                    () -> "O+:1", o -> o instanceof String s && s.contains(":"));

    static { BUILDER.pop(); }

    // ------------------------------------------------------------ climate
    static { BUILDER.comment("Body heat, wetness and clothing. Temperatures are in degrees Celsius.").push("climate"); }

    public static final ModConfigSpec.DoubleValue TEMP_PER_BIOME_UNIT = BUILDER
            .comment("Air temperature = biome temperature x this + tempOffset (plains 0.8 -> 15 C, snowy 0 -> -5 C).")
            .defineInRange("tempPerBiomeUnit", 25.0, 0.0, 100.0);
    public static final ModConfigSpec.DoubleValue TEMP_OFFSET = BUILDER
            .defineInRange("tempOffset", -5.0, -100.0, 100.0);
    public static final ModConfigSpec.DoubleValue ALTITUDE_DROP_PER_BLOCK = BUILDER
            .comment("Degrees lost per block above sea level.")
            .defineInRange("altitudeDropPerBlock", 0.06, 0.0, 10.0);
    public static final ModConfigSpec.DoubleValue NIGHT_DROP = BUILDER
            .comment("Degrees lost at night.")
            .defineInRange("nightDrop", 8.0, 0.0, 100.0);
    public static final ModConfigSpec.DoubleValue RAIN_DROP = BUILDER
            .comment("Degrees lost when rain or snow falls on you.")
            .defineInRange("rainDrop", 5.0, 0.0, 100.0);
    public static final ModConfigSpec.DoubleValue SHELTER_BONUS = BUILDER
            .comment("Degrees gained under a roof.")
            .defineInRange("shelterBonus", 3.0, 0.0, 100.0);
    public static final ModConfigSpec.DoubleValue FIRE_HEAT = BUILDER
            .comment("Degrees gained right next to a fire (less further away, none beyond fireRadius).")
            .defineInRange("fireHeat", 20.0, 0.0, 100.0);
    public static final ModConfigSpec.IntValue FIRE_RADIUS = BUILDER
            .comment("How far (blocks) a fire, campfire, lava or lit furnace warms you.")
            .defineInRange("fireRadius", 4, 0, 8);
    public static final ModConfigSpec.DoubleValue TORCH_WARMTH = BUILDER
            .comment("A torch or lantern, placed nearby or held, warms you this share of a fire (0.35 = about 7 degrees).")
            .defineInRange("torchWarmth", 0.35, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue WATER_DROP = BUILDER
            .comment("Degrees lost while swimming.")
            .defineInRange("waterDrop", 10.0, 0.0, 100.0);
    public static final ModConfigSpec.DoubleValue INSULATION_DEGREES = BUILDER
            .comment("Degrees gained from full insulation (1.0). Each piece adds its own insulation.")
            .defineInRange("insulationDegrees", 25.0, 0.0, 100.0);
    public static final ModConfigSpec.DoubleValue WET_SKIN_PENALTY = BUILDER
            .comment("Degrees lost with completely wet skin.")
            .defineInRange("wetSkinPenalty", 10.0, 0.0, 100.0);
    public static final ModConfigSpec.DoubleValue COMFORT_TEMP = BUILDER
            .comment("Felt temperature that is perfectly comfortable.")
            .defineInRange("comfortTemp", 18.0, -50.0, 50.0);
    public static final ModConfigSpec.DoubleValue COMFORT_RANGE = BUILDER
            .comment("Degrees away from comfortTemp that count as fully hot or fully cold.")
            .defineInRange("comfortRange", 15.0, 1.0, 100.0);
    public static final ModConfigSpec.DoubleValue HEAT_CHANGE_RATE = BUILDER
            .comment("How fast body heat moves toward the felt temperature, per second (heat runs -1 to 1).")
            .defineInRange("heatChangeRate", 0.02, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue COLD_THRESHOLD = BUILDER
            .comment("Body heat at or below this counts as cold (-1 = freezing).")
            .defineInRange("coldThreshold", -0.3, -1.0, 0.0);
    public static final ModConfigSpec.DoubleValue FREEZING_THRESHOLD = BUILDER
            .defineInRange("freezingThreshold", -0.7, -1.0, 0.0);
    public static final ModConfigSpec.DoubleValue HOT_THRESHOLD = BUILDER
            .defineInRange("hotThreshold", 0.5, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue COLD_CATCH_CHANCE_PER_MINUTE = BUILDER
            .comment("Per-minute chance of catching a cold while cold (doubled while freezing).")
            .defineInRange("coldCatchChancePerMinute", 0.08, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue FREEZING_DAMAGE = BUILDER
            .comment("Health lost per second while freezing.")
            .defineInRange("freezingDamage", 0.03, 0.0, 20.0);
    public static final ModConfigSpec.DoubleValue COLD_ENERGY_DRAIN = BUILDER
            .comment("Extra energy used per second while cold (shivering).")
            .defineInRange("coldEnergyDrain", 0.4, 0.0, 100.0);
    public static final ModConfigSpec.DoubleValue HOT_WATER_DRAIN = BUILDER
            .comment("Extra water used per second while hot (sweating).")
            .defineInRange("hotWaterDrain", 0.8, 0.0, 100.0);
    public static final ModConfigSpec.DoubleValue RAIN_WET_RATE = BUILDER
            .comment("Wetness gained per second in rain, before waterproofing (wetness runs 0 to 1).")
            .defineInRange("rainWetRate", 0.01, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue SWIM_WET_RATE = BUILDER
            .comment("Wetness gained per second in water.")
            .defineInRange("swimWetRate", 0.2, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue DRY_RATE = BUILDER
            .comment("Wetness lost per second while not getting wet.")
            .defineInRange("dryRate", 0.003, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue FIRE_DRY_RATE = BUILDER
            .comment("Extra wetness lost per second right next to a fire.")
            .defineInRange("fireDryRate", 0.02, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue CLOTHING_WEAR_PER_DAMAGE = BUILDER
            .comment("Condition points worn clothing loses per point of damage you take.")
            .defineInRange("clothingWearPerDamage", 2.0, 0.0, 100.0);

    static { BUILDER.pop(); }

    // ------------------------------------------------------------ food and water
    static { BUILDER.comment("Food decay and water safety.").push("food"); }

    public static final ModConfigSpec.DoubleValue DRIED_SHELF_MULTIPLIER = BUILDER
            .comment("Dried (smoked) food keeps this many times longer than its listed shelf life.")
            .defineInRange("driedShelfMultiplier", 4.0, 1.0, 100.0);
    public static final ModConfigSpec.DoubleValue INVENTORY_DECAY_MULTIPLIER = BUILDER
            .comment("Food carried in your inventory ages this many times faster than food in storage.")
            .defineInRange("inventoryDecayMultiplier", 1.5, 1.0, 10.0);
    public static final ModConfigSpec.DoubleValue ROTTEN_NUTRITION = BUILDER
            .comment("Rotten food gives this share of its normal energy and water.")
            .defineInRange("rottenNutrition", 0.25, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue ROTTEN_POISON_CHANCE = BUILDER
            .comment("Chance that eating rotten food gives food poisoning.")
            .defineInRange("rottenPoisonChance", 0.8, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue SOURCE_DRINK_WATER = BUILDER
            .comment("Water gained per sip straight from a river or pond (sneak and use an empty hand on water).")
            .defineInRange("sourceDrinkWater", 250.0, 0.0, 10000.0);
    public static final ModConfigSpec.DoubleValue BUCKET_DRINK_WATER = BUILDER
            .comment("Water from drinking a whole water bucket (sneak and use it). Unboiled: same cholera risk as a river.")
            .defineInRange("bucketDrinkWater", 800.0, 0.0, 10000.0);
    public static final ModConfigSpec.DoubleValue SOURCE_CHOLERA_CHANCE = BUILDER
            .comment("Chance of cholera per sip straight from a river or pond.")
            .defineInRange("sourceCholeraChance", 0.1, 0.0, 1.0);

    static { BUILDER.pop(); }

    // ------------------------------------------------------------ scarcity engine
    static { BUILDER.comment("The Scarcity Engine: server-wide loot economy. Loot types live in data/<ns>/wasteline/scarcity/.").push("scarcity"); }

    public static final ModConfigSpec.BooleanValue SCARCITY_ENABLED = BUILDER
            .comment("Spawn and clean up loot.")
            .define("enabled", true);
    public static final ModConfigSpec.IntValue EXCLUSION_RADIUS = BUILDER
            .comment("Loot never spawns within this many blocks of a player.")
            .defineInRange("exclusionRadius", 48, 0, 512);
    public static final ModConfigSpec.DoubleValue LOOT_MULTIPLIER = BUILDER
            .comment("Multiplies every loot type's nominal and minimum counts (the JSON values are tuned for a small map;",
                    "raise this for big maps or many players).")
            .defineInRange("lootMultiplier", 3.0, 0.1, 100.0);
    public static final ModConfigSpec.IntValue SPAWN_ATTEMPTS_PER_TICK = BUILDER
            .comment("Spawn point checks per server tick (spreads the work; raise to restock faster).")
            .defineInRange("spawnAttemptsPerTick", 8, 0, 1000);
    public static final ModConfigSpec.IntValue CLEANUP_CHECKS_PER_TICK = BUILDER
            .comment("Spawned-loot records checked per server tick for despawn or pickup.")
            .defineInRange("cleanupChecksPerTick", 64, 0, 10000);
    public static final ModConfigSpec.IntValue MAX_SPAWNS_PER_RESTOCK = BUILDER
            .comment("Most items of one type spawned per restock cycle.")
            .defineInRange("maxSpawnsPerRestock", 4, 1, 1000);
    public static final ModConfigSpec.IntValue MAX_SPAWN_POINTS = BUILDER
            .comment("Upper limit on discovered spawn points in the overworld.")
            .defineInRange("maxSpawnPoints", 50000, 0, 1000000);
    public static final ModConfigSpec.ConfigValue<List<? extends String>> TIER_RINGS = BUILDER
            .comment("Loot tier by distance from world spawn, as \"maxDistance:tier\" (first match wins).",
                    "Beyond the last ring the tier is outerTier. JSON zones override these.")
            .defineListAllowEmpty("tierRings", List.of("800:1", "2000:2", "4000:3"), () -> "800:1",
                    o -> o instanceof String s && s.contains(":"));
    public static final ModConfigSpec.IntValue OUTER_TIER = BUILDER
            .defineInRange("outerTier", 4, 1, 10);
    public static final ModConfigSpec.BooleanValue STARTER_KIT = BUILDER
            .comment("Give fresh survivors a starter kit (data/<ns>/wasteline/scarcity/starter_kits/).")
            .define("starterKit", true);

    static { BUILDER.pop(); }

    // ------------------------------------------------------------ infected and wildlife
    static { BUILDER.comment("Infected senses, spawning and wildlife. Per-type stats are in the wasteline:infected_stats data map.").push("infected"); }

    public static final ModConfigSpec.IntValue INFECTED_BODY_SECONDS = BUILDER
            .comment("How long a dead infected's body stays on the ground.")
            .defineInRange("infectedBodySeconds", 300, 1, 3600);
    public static final ModConfigSpec.DoubleValue INFECTED_LOOT_CHANCE = BUILDER
            .comment("Chance a killed infected drops one item fitting its kind (police gear, military kit, medical, town loot).")
            .defineInRange("infectedLootChance", 0.35, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue SIGHT_RANGE = BUILDER
            .comment("How far (blocks) infected see a standing survivor in daylight (times the type's sight multiplier).")
            .defineInRange("sightRange", 24.0, 1.0, 128.0);
    public static final ModConfigSpec.DoubleValue FIELD_OF_VIEW = BUILDER
            .comment("Width of the sight cone in degrees. Outside it, infected only notice what they hear.")
            .defineInRange("fieldOfView", 120.0, 10.0, 360.0);
    public static final ModConfigSpec.DoubleValue CROUCH_SIGHT_MULTIPLIER = BUILDER
            .comment("Sight range is multiplied by this against a crouching survivor.")
            .defineInRange("crouchSightMultiplier", 0.4, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue NIGHT_SIGHT_MULTIPLIER = BUILDER
            .comment("Sight range is multiplied by this at night.")
            .defineInRange("nightSightMultiplier", 0.6, 0.0, 1.0);
    public static final ModConfigSpec.IntValue LOSE_TARGET_SECONDS = BUILDER
            .comment("A chasing infected gives up after not seeing its target for this long, then searches where it last saw it.")
            .defineInRange("loseTargetSeconds", 4, 1, 600);
    public static final ModConfigSpec.IntValue SEARCH_SECONDS = BUILDER
            .comment("How long infected search around a last-known position or a noise.")
            .defineInRange("searchSeconds", 15, 1, 600);
    public static final ModConfigSpec.DoubleValue SCREAMER_RADIUS = BUILDER
            .comment("A screamer that spots a survivor pulls every infected within this many blocks.")
            .defineInRange("screamerRadius", 32.0, 0.0, 256.0);
    public static final ModConfigSpec.IntValue SCREAMER_COOLDOWN_SECONDS = BUILDER
            .defineInRange("screamerCooldownSeconds", 15, 0, 3600);
    public static final ModConfigSpec.DoubleValue NOISE_MULTIPLIER = BUILDER
            .comment("Multiplies every noise radius from the wasteline:noise data map.")
            .defineInRange("noiseMultiplier", 1.0, 0.0, 10.0);
    public static final ModConfigSpec.DoubleValue WALK_NOISE = BUILDER
            .comment("Footstep noise radius while walking (crouching makes none).")
            .defineInRange("walkNoise", 5.0, 0.0, 128.0);
    public static final ModConfigSpec.DoubleValue SPRINT_NOISE = BUILDER
            .comment("Footstep noise radius while sprinting.")
            .defineInRange("sprintNoise", 14.0, 0.0, 128.0);

    public static final ModConfigSpec.BooleanValue INFECTED_SPAWNING = BUILDER
            .comment("Spawn infected around survivors.")
            .define("infectedSpawning", true);
    public static final ModConfigSpec.IntValue INFECTED_SPAWN_INTERVAL = BUILDER
            .comment("Ticks between spawn checks per survivor.")
            .defineInRange("infectedSpawnInterval", 100, 1, 100000);
    public static final ModConfigSpec.ConfigValue<List<? extends String>> INFECTED_CAP_BY_TIER = BUILDER
            .comment("Most infected near one survivor (within 64 blocks), by loot tier: \"tier:cap\".")
            .defineListAllowEmpty("infectedCapByTier", List.of("1:5", "2:7", "3:9", "4:12"), () -> "1:5",
                    o -> o instanceof String s && s.contains(":"));
    public static final ModConfigSpec.ConfigValue<List<? extends String>> INFECTED_WEIGHTS = BUILDER
            .comment("Spawn weights per type for tiers 1-4, as \"type:w1,w2,w3,w4\".")
            .defineListAllowEmpty("infectedWeights", List.of("civilian:80,60,40,25", "police:8,18,20,15",
                    "soldier:0,6,20,30", "armored:0,0,5,15", "screamer:12,12,10,10", "hazmat:0,4,5,5"),
                    () -> "civilian:1,1,1,1", o -> o instanceof String s && s.contains(":"));
    public static final ModConfigSpec.IntValue INFECTED_SPAWN_MIN_DISTANCE = BUILDER
            .defineInRange("infectedSpawnMinDistance", 24, 8, 128);
    public static final ModConfigSpec.IntValue INFECTED_SPAWN_MAX_DISTANCE = BUILDER
            .defineInRange("infectedSpawnMaxDistance", 48, 16, 160);
    public static final ModConfigSpec.BooleanValue DISABLE_VANILLA_HOSTILES = BUILDER
            .comment("Stop vanilla monsters (zombies, skeletons, creepers...) spawning naturally in the overworld.")
            .define("disableVanillaHostiles", true);

    public static final ModConfigSpec.BooleanValue HOSTILE_WOLVES = BUILDER
            .comment("Wild wolves hunt survivors.")
            .define("hostileWolves", true);
    public static final ModConfigSpec.DoubleValue WOLF_PACK_CHANCE_PER_MINUTE = BUILDER
            .comment("Per-minute chance a wolf pack appears near a survivor in a forest or taiga at night.")
            .defineInRange("wolfPackChancePerMinute", 0.04, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue BEAR_CHANCE_PER_MINUTE = BUILDER
            .comment("Per-minute chance a bear appears near a survivor in a forest or taiga.")
            .defineInRange("bearChancePerMinute", 0.03, 0.0, 1.0);

    static { BUILDER.pop(); }

    // ------------------------------------------------------------ gunfire (TaCZ compat)
    static { BUILDER.comment("Guns, when the TaCZ gun mod is installed. Without TaCZ these do nothing.").push("gunfire"); }

    public static final ModConfigSpec.DoubleValue GUNSHOT_NOISE = BUILDER
            .comment("How far (blocks) infected hear a gunshot.")
            .defineInRange("gunshotNoise", 80.0, 0.0, 512.0);
    public static final ModConfigSpec.DoubleValue GUN_WEAR_CHANCE_PER_SHOT = BUILDER
            .comment("Chance per shot that the gun loses 1 condition point.")
            .defineInRange("gunWearChancePerShot", 0.03, 0.0, 1.0);
    public static final ModConfigSpec.ConfigValue<List<? extends String>> GUN_JAM_CHANCE = BUILDER
            .comment("Chance a trigger pull jams, by gun condition state: \"state:chance\".")
            .defineListAllowEmpty("gunJamChance", List.of("pristine:0.0", "worn:0.01", "damaged:0.03",
                    "badly_damaged:0.08", "ruined:1.0"), () -> "pristine:0.0", o -> o instanceof String s && s.contains(":"));

    static { BUILDER.pop(); }

    // ------------------------------------------------------------ base building
    static { BUILDER.comment("Base building, locks, flag territory, decay and raiding.").push("base"); }

    public static final ModConfigSpec.IntValue PLANKS_PER_STAGE = BUILDER
            .comment("Planks used per build stage of a fence or gate.")
            .defineInRange("planksPerStage", 4, 0, 64);
    public static final ModConfigSpec.IntValue NAILS_PER_STAGE = BUILDER
            .comment("Nails used per build stage.")
            .defineInRange("nailsPerStage", 6, 0, 64);
    public static final ModConfigSpec.IntValue LOCK_MAX_ATTEMPTS = BUILDER
            .comment("Wrong codes in a row before a code lock freezes.")
            .defineInRange("lockMaxAttempts", 3, 1, 100);
    public static final ModConfigSpec.IntValue LOCK_FREEZE_SECONDS = BUILDER
            .comment("How long a code lock stays frozen after too many wrong codes.")
            .defineInRange("lockFreezeSeconds", 30, 0, 86400);
    public static final ModConfigSpec.IntValue TERRITORY_RADIUS = BUILDER
            .comment("A raised flag protects base parts and storage within this many blocks from decay.")
            .defineInRange("territoryRadius", 48, 1, 512);
    public static final ModConfigSpec.IntValue FLAG_REFRESH_SECONDS = BUILDER
            .comment("A flag protects its territory for this long after it was last raised (default 5 days).")
            .defineInRange("flagRefreshSeconds", 432000, 60, 100000000);
    public static final ModConfigSpec.IntValue BASE_PART_LIFETIME_SECONDS = BUILDER
            .comment("Fences, gates and flagpoles outside a protected territory decay after this long untouched (default 3 days).")
            .defineInRange("basePartLifetimeSeconds", 259200, 60, 100000000);
    public static final ModConfigSpec.IntValue STORAGE_LIFETIME_SECONDS = BUILDER
            .comment("Chests and barrels placed by players, outside a protected territory, vanish (with their contents)",
                    "after this long without being opened (default 3 days). 0 = storage never decays.")
            .defineInRange("storageLifetimeSeconds", 259200, 0, 100000000);
    public static final ModConfigSpec.IntValue DECAY_CHECKS_PER_TICK = BUILDER
            .defineInRange("decayChecksPerTick", 16, 1, 10000);
    public static final ModConfigSpec.ConfigValue<List<? extends String>> RAID_WINDOWS = BUILDER
            .comment("When raid tools work, in server local time, as \"DAY HH-HH\" (DAY = MON..SUN or ALL).",
                    "Empty = raiding is always allowed.")
            .defineListAllowEmpty("raidWindows", List.of(), () -> "ALL 18-23", o -> o instanceof String);

    static { BUILDER.pop(); }

    // ------------------------------------------------------------ hazards and dynamic events
    static { BUILDER.comment("Gas zones and dynamic events. Static gas zones: data/<ns>/wasteline/hazard/gas_zones/*.json.").push("hazard"); }

    public static final ModConfigSpec.DoubleValue GAS_BLOOD_LOSS = BUILDER
            .comment("Blood lost per second in gas without full protection.")
            .defineInRange("gasBloodLoss", 12.0, 0.0, 1000.0);
    public static final ModConfigSpec.DoubleValue GAS_POISON_CHANCE = BUILDER
            .comment("Chance per second in gas, unprotected, of gas poisoning.")
            .defineInRange("gasPoisonChance", 0.15, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue FILTER_WEAR = BUILDER
            .comment("Gas mask filter life (0-100) used per second in gas.")
            .defineInRange("filterWear", 0.4, 0.0, 100.0);
    public static final ModConfigSpec.BooleanValue DYNAMIC_GAS = BUILDER
            .comment("Contaminated areas appear at random, announced by flares.")
            .define("dynamicGas", true);
    public static final ModConfigSpec.IntValue DYNAMIC_GAS_INTERVAL = BUILDER
            .comment("Average seconds between new dynamic gas zones.")
            .defineInRange("dynamicGasInterval", 3600, 60, 10000000);
    public static final ModConfigSpec.IntValue DYNAMIC_GAS_WARNING = BUILDER
            .comment("Seconds of flares before the gas arrives.")
            .defineInRange("dynamicGasWarning", 120, 0, 3600);
    public static final ModConfigSpec.IntValue DYNAMIC_GAS_DURATION = BUILDER
            .comment("Seconds a dynamic gas zone lasts.")
            .defineInRange("dynamicGasDuration", 900, 60, 86400);
    public static final ModConfigSpec.IntValue DYNAMIC_GAS_RADIUS = BUILDER
            .defineInRange("dynamicGasRadius", 40, 4, 512);

    public static final ModConfigSpec.BooleanValue DYNAMIC_EVENTS = BUILDER
            .comment("Helicopter crashes, police wrecks and convoys appear with loot and guards.")
            .define("dynamicEvents", true);
    public static final ModConfigSpec.IntValue EVENT_INTERVAL = BUILDER
            .comment("Average seconds between dynamic events.")
            .defineInRange("eventInterval", 1800, 60, 10000000);
    public static final ModConfigSpec.IntValue EVENT_LIFETIME = BUILDER
            .comment("Seconds an event stays before it is cleared away.")
            .defineInRange("eventLifetime", 2400, 60, 10000000);
    public static final ModConfigSpec.IntValue EVENT_MIN_PLAYER_DISTANCE = BUILDER
            .comment("Events never appear (or despawn) within this many blocks of a player.")
            .defineInRange("eventMinPlayerDistance", 96, 0, 4096);
    public static final ModConfigSpec.IntValue EVENT_SEARCH_RADIUS = BUILDER
            .comment("Events appear within this many blocks of world spawn.")
            .defineInRange("eventSearchRadius", 1500, 64, 30000);
    public static final ModConfigSpec.IntValue EVENT_MAX_ACTIVE = BUILDER
            .defineInRange("eventMaxActive", 3, 0, 50);

    static { BUILDER.pop(); }

    // ------------------------------------------------------------ vehicles
    static { BUILDER.comment("Cars. Speeds are in blocks per tick (0.5 = 10 blocks/s).").push("vehicles"); }

    public static final ModConfigSpec.DoubleValue CAR_MAX_SPEED = BUILDER
            .defineInRange("carMaxSpeed", 0.55, 0.05, 3.0);
    public static final ModConfigSpec.DoubleValue CAR_ACCELERATION = BUILDER
            .defineInRange("carAcceleration", 0.012, 0.001, 1.0);
    public static final ModConfigSpec.DoubleValue CAR_BRAKING = BUILDER
            .defineInRange("carBraking", 0.03, 0.001, 1.0);
    public static final ModConfigSpec.DoubleValue CAR_REVERSE_SPEED = BUILDER
            .defineInRange("carReverseSpeed", 0.15, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue CAR_TURN_RATE = BUILDER
            .comment("Degrees turned per tick at full steering.")
            .defineInRange("carTurnRate", 3.5, 0.1, 45.0);
    public static final ModConfigSpec.DoubleValue CAR_TANK = BUILDER
            .comment("Fuel tank size in litres.")
            .defineInRange("carTank", 40.0, 1.0, 1000.0);
    public static final ModConfigSpec.DoubleValue CAR_FUEL_PER_BLOCK = BUILDER
            .comment("Litres of fuel burned per block driven.")
            .defineInRange("carFuelPerBlock", 0.004, 0.0, 10.0);
    public static final ModConfigSpec.DoubleValue NO_RADIATOR_SPEED = BUILDER
            .comment("Without a radiator the engine overheats: top speed is multiplied by this.")
            .defineInRange("noRadiatorSpeed", 0.5, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue CAR_FLOOD_DEPTH = BUILDER
            .comment("Water deeper than this (blocks) stalls the engine.")
            .defineInRange("carFloodDepth", 0.6, 0.0, 5.0);
    public static final ModConfigSpec.DoubleValue CAR_DRIVABLE_CHANCE = BUILDER
            .comment("Chance that a car generated in a town, hamlet or military zone has every part and a little fuel.",
                    "The rest are wrecks missing one to three parts.")
            .defineInRange("carDrivableChance", 0.2, 0.0, 1.0);

    static { BUILDER.pop(); }

    // ------------------------------------------------------------ navigation and radios
    static { BUILDER.comment("Maps, compass, GPS and radios.").push("navigation"); }

    public static final ModConfigSpec.BooleanValue HIDE_COORDINATES = BUILDER
            .comment("At server start, turn on the reduced_debug_info gamerule (no coordinates on F3) and turn off",
                    "the locator_bar gamerule (no arrows toward other players). Survivors navigate by map, compass and GPS.")
            .define("hideCoordinates", true);
    public static final ModConfigSpec.ConfigValue<List<? extends String>> LOGIN_MESSAGES = BUILDER
            .comment("Raw JSON text components sent to every player on login, for minimap mods that read",
                    "server instructions from chat (see your minimap mod's documentation for its codes). Empty by default.")
            .defineListAllowEmpty("loginMessages", List.of(), () -> "{\"text\":\"\"}", o -> o instanceof String);
    public static final ModConfigSpec.IntValue RADIO_CHANNELS = BUILDER
            .comment("Number of radio channels.")
            .defineInRange("radioChannels", 8, 1, 99);
    public static final ModConfigSpec.IntValue RADIO_RANGE = BUILDER
            .comment("How far (blocks) a radio transmission reaches, in the same dimension.")
            .defineInRange("radioRange", 2000, 16, 100000);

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
