package com.wasteline.world;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntBinaryOperator;

import com.wasteline.world.SettlementLayout.Part;
import com.wasteline.world.SettlementLayout.Plan;

import net.minecraft.core.Direction;

/**
 * Pure planner for the roads between towns. Towns sit one per cell of a grid (the towns structure set's
 * random spread). Each town is joined to its east and south neighbours by an L-shaped paved road:
 * <ul>
 *   <li>to the east: out along the town's main street (east-west), then north or south into the neighbour
 *       along its cross street;</li>
 *   <li>to the south: out along the town's cross street (north-south), then east or west into the neighbour
 *       along its main street.</li>
 * </ul>
 * So roads always enter and leave towns on their own streets. Near a town, road tiles that are not on its
 * street lines are left out (they would cut through houses), as are tiles in water and near world spawn.
 * Roads are worked out chunk by chunk: {@link #tilesInChunk} returns only the tiles centred in one chunk.
 */
public final class RoadPlanner {
    /** Where the town of a grid cell would be (block x, z). */
    @FunctionalInterface
    public interface TownGrid {
        int[] center(int cellX, int cellZ);
    }

    private static final int TILE = Part.STREET.width; // 8 blocks long, 5 wide

    private RoadPlanner() {
    }

    /**
     * Road tiles whose centre lies in chunk (chunkX, chunkZ). {@code spacing} is the grid cell size in chunks;
     * {@code spawnClearance} keeps roads this many blocks away from 0,0 (the spawn city has its own streets).
     */
    public static List<Plan> tilesInChunk(int chunkX, int chunkZ, int spacing, TownGrid grid, IntBinaryOperator ground,
                                          int seaLevel, int spawnClearance) {
        int minX = chunkX * 16, minZ = chunkZ * 16, maxX = minX + 15, maxZ = minZ + 15;
        int ci = Math.floorDiv(chunkX, spacing), cj = Math.floorDiv(chunkZ, spacing);
        List<int[]> towns = new ArrayList<>();
        for (int a = ci - 3; a <= ci + 2; a++) {
            for (int b = cj - 3; b <= cj + 2; b++) {
                towns.add(grid.center(a, b));
            }
        }
        List<Plan> tiles = new ArrayList<>();
        for (int a = ci - 2; a <= ci + 1; a++) {
            for (int b = cj - 2; b <= cj + 1; b++) {
                int[] from = grid.center(a, b), east = grid.center(a + 1, b), south = grid.center(a, b + 1);
                // East: along from's main street (z = from.z), then along east's cross street (x = east.x).
                horizontal(tiles, from[1], from[0], east[0], minX, minZ, maxX, maxZ);
                vertical(tiles, east[0], from[1], east[1], minX, minZ, maxX, maxZ);
                // South: along from's cross street (x = from.x), then along south's main street (z = south.z).
                vertical(tiles, from[0], from[1], south[1], minX, minZ, maxX, maxZ);
                horizontal(tiles, south[1], from[0], south[0], minX, minZ, maxX, maxZ);
            }
        }
        List<Plan> out = new ArrayList<>();
        for (Plan t : tiles) {
            int x = t.box().getCenter().getX(), z = t.box().getCenter().getZ();
            if (Math.abs(x) < spawnClearance && Math.abs(z) < spawnClearance) {
                continue;
            }
            if (blockedByTown(t, towns) || out.stream().anyMatch(o -> o.box().equals(t.box()))) {
                continue;
            }
            int y = ground.applyAsInt(x, z);
            if (y <= seaLevel) {
                continue; // no bridges (yet)
            }
            out.add(Plan.at(Part.STREET, t.box().minX(), y - 1, t.box().minZ(), t.facing()));
        }
        return out;
    }

    /** Tiles of an east-west road along z = line between x1 and x2 that are centred in the chunk. */
    private static void horizontal(List<Plan> tiles, int line, int x1, int x2, int minX, int minZ, int maxX, int maxZ) {
        if (line < minZ || line > maxZ) {
            return;
        }
        int lo = Math.min(x1, x2), hi = Math.max(x1, x2);
        for (int x0 = Math.floorDiv(minX - TILE, TILE) * TILE; x0 <= maxX; x0 += TILE) {
            int center = x0 + TILE / 2;
            if (center >= minX && center <= maxX && x0 + TILE - 1 >= lo && x0 <= hi) {
                tiles.add(Plan.at(Part.STREET, x0, 0, line - 2, Direction.SOUTH));
            }
        }
    }

    /** Tiles of a north-south road along x = line between z1 and z2 that are centred in the chunk. */
    private static void vertical(List<Plan> tiles, int line, int z1, int z2, int minX, int minZ, int maxX, int maxZ) {
        if (line < minX || line > maxX) {
            return;
        }
        int lo = Math.min(z1, z2), hi = Math.max(z1, z2);
        for (int z0 = Math.floorDiv(minZ - TILE, TILE) * TILE; z0 <= maxZ; z0 += TILE) {
            int center = z0 + TILE / 2;
            if (center >= minZ && center <= maxZ && z0 + TILE - 1 >= lo && z0 <= hi) {
                tiles.add(Plan.at(Part.STREET, line - 2, 0, z0, Direction.EAST));
            }
        }
    }

    /**
     * True if the tile is inside a town's built-up area (around its main and cross streets) but not on one of
     * those streets' lines.
     */
    static boolean blockedByTown(Plan tile, List<int[]> towns) {
        int x = tile.box().getCenter().getX(), z = tile.box().getCenter().getZ();
        boolean alongX = tile.facing().getAxis() == Direction.Axis.Z; // an east-west tile
        for (int[] t : towns) {
            int dx = Math.abs(x - t[0]), dz = Math.abs(z - t[1]);
            boolean inTown = (dx <= 72 && dz <= 26) || (dx <= 26 && dz <= 56);
            if (!inTown) {
                continue;
            }
            boolean onMain = alongX && tile.box().minZ() + 2 == t[1];
            boolean onCross = !alongX && tile.box().minX() + 2 == t[0];
            if (!onMain && !onCross) {
                return true;
            }
        }
        return false;
    }
}
