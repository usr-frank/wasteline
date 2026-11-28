package com.wasteline.scarcity;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.ChunkAccess;

/** Test access to spawn-point discovery. */
public final class ScarcityEventsAccess {
    public record Found(BlockPos pos, List<String> usage) {
    }

    private ScarcityEventsAccess() {
    }

    public static List<Found> findMarkers(ChunkAccess chunk) {
        return ScarcityEvents.findMarkers(chunk).stream().map(f -> new Found(f.pos(), f.usage())).toList();
    }
}
