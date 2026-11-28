package com.wasteline.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Server config (per world, synced to clients). Every tunable rate and threshold
 * in WASTELINE belongs here or in datapack JSON, never hard-coded.
 */
public final class WastelineConfig {
    /** Bump when a config key is renamed or its meaning changes, and add a migration. */
    public static final int CURRENT_CONFIG_VERSION = 1;

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.IntValue CONFIG_VERSION = BUILDER
            .comment("Config format version. Do not edit; used to migrate old configs.")
            .defineInRange("configVersion", CURRENT_CONFIG_VERSION, 1, Integer.MAX_VALUE);

    public static final ModConfigSpec SERVER_SPEC = BUILDER.build();

    private WastelineConfig() {
    }
}
