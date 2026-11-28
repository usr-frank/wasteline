package com.wasteline.world;

import java.util.List;

/**
 * Original place names for generated settlements, built from two plain English word parts ("Salt" +
 * "wick" = "Saltwick"). The same world seed and position always give the same name.
 */
public final class SettlementNames {
    private static final List<String> FIRST = List.of(
            "Ash", "Birch", "Black", "Brine", "Cold", "Crow", "Elm", "Fen", "Fog", "Gull", "Grey", "Hollow",
            "Iron", "Kelp", "Lark", "Marsh", "Mill", "North", "Oak", "Pine", "Raven", "Rock", "Rust", "Salt",
            "Sand", "Shale", "Silver", "Stone", "Thorn", "Tide", "West", "White", "Wolf", "Wren", "Heron", "Moss");
    private static final List<String> SECOND = List.of(
            "bay", "brook", "bury", "by", "cliff", "cove", "dale", "field", "ford", "gate", "haven", "holm",
            "hurst", "mere", "mouth", "port", "ridge", "stead", "ton", "vale", "wick", "worth", "moor", "well");

    private SettlementNames() {
    }

    /** A name for the settlement at block x/z in a world with this seed. */
    public static String name(long seed, int x, int z) {
        long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (z * 0xC2B2AE3D27D4EB4FL);
        h ^= h >>> 31;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 27;
        String a = FIRST.get((int) Math.floorMod(h, (long) FIRST.size()));
        String b = SECOND.get((int) Math.floorMod(h >>> 16, (long) SECOND.size()));
        return a + b;
    }
}
