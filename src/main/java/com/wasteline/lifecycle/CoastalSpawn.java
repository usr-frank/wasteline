package com.wasteline.lifecycle;

import java.util.List;
import java.util.Optional;

import com.wasteline.config.WastelineConfig;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Picks where a fresh survivor washes up: a random point in a configured spawn
 * area, or, if none are configured, a random beach near the world spawn.
 */
public final class CoastalSpawn {
    private static final int TRIES_PER_AREA = 16;

    private CoastalSpawn() {
    }

    public static Optional<Vec3> find(ServerLevel overworld, RandomSource random) {
        List<? extends String> areas = WastelineConfig.SPAWN_AREAS.get();
        if (!areas.isEmpty()) {
            return fromAreas(overworld, random, areas);
        }
        return findBeach(overworld, random);
    }

    private static Optional<Vec3> fromAreas(ServerLevel level, RandomSource random, List<? extends String> areas) {
        for (int i = 0; i < TRIES_PER_AREA; i++) {
            String[] p = areas.get(random.nextInt(areas.size())).split(",");
            int cx = Integer.parseInt(p[0].trim());
            int cz = Integer.parseInt(p[1].trim());
            int r = Integer.parseInt(p[2].trim());
            int x = cx + (r == 0 ? 0 : random.nextInt(2 * r + 1) - r);
            int z = cz + (r == 0 ? 0 : random.nextInt(2 * r + 1) - r);
            Optional<Vec3> spot = safeSurface(level, x, z);
            if (spot.isPresent()) {
                return spot;
            }
        }
        return Optional.empty();
    }

    private static Optional<Vec3> findBeach(ServerLevel level, RandomSource random) {
        BlockPos center = level.getRespawnData().pos();
        int radius = WastelineConfig.BEACH_SEARCH_RADIUS.get();
        int attempts = WastelineConfig.BEACH_SEARCH_ATTEMPTS.get();
        int seaLevel = level.getSeaLevel();
        for (int i = 0; i < attempts; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double dist = Math.sqrt(random.nextDouble()) * radius;
            int x = center.getX() + (int) (Math.cos(angle) * dist);
            int z = center.getZ() + (int) (Math.sin(angle) * dist);
            // Biome lookup uses the biome source for unloaded chunks: cheap, no chunk generation.
            if (!level.getBiome(new BlockPos(x, seaLevel, z)).is(BiomeTags.IS_BEACH)) {
                continue;
            }
            Optional<Vec3> spot = safeSurface(level, x, z);
            if (spot.isPresent()) {
                return spot;
            }
        }
        return Optional.empty();
    }

    /** Top of the ground at x/z if it is dry land; loads (or generates) that one chunk. */
    private static Optional<Vec3> safeSurface(ServerLevel level, int x, int z) {
        level.getChunk(x >> 4, z >> 4);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        BlockPos ground = new BlockPos(x, y - 1, z);
        if (y <= level.getMinY() || !level.getBlockState(ground).getFluidState().isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Vec3(x + 0.5, y, z + 0.5));
    }
}
