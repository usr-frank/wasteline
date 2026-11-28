package com.wasteline.world;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntBinaryOperator;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Pure planner for towns and military zones: where each building, road and wall segment goes and at
 * what height. Works from a ground-height function, so GameTests can plan on made-up terrain.
 */
public final class SettlementLayout {

    /** Everything a settlement is made of. Sizes are local: x = width (door side), z = depth, y = height. */
    public enum Part {
        HOUSE(9, 6, 7), SHOP(11, 6, 8), CLINIC(11, 6, 9), POLICE(12, 6, 9), BARN(12, 8, 10), WORKSHOP(10, 6, 8),
        BARRACKS(14, 6, 8), TENT(6, 4, 5), TOWER(5, 11, 5), SHED(6, 5, 5),
        ROAD(8, 4, 5), WALL(6, 4, 1), CAR(3, 2, 5);

        public final int width, height, depth;

        Part(int width, int height, int depth) {
            this.width = width;
            this.height = height;
            this.depth = depth;
        }

        public boolean isBuilding() {
            return this != ROAD && this != WALL && this != CAR;
        }
    }

    /** One piece: kind, world box (the floor is the box's lowest layer), and which way it faces. */
    public record Plan(Part part, BoundingBox box, Direction facing) {
        public static Plan at(Part part, int west, int floorY, int north, Direction facing) {
            BoundingBox box = facing.getAxis() == Direction.Axis.Z
                    ? new BoundingBox(west, floorY, north, west + part.width - 1, floorY + part.height - 1, north + part.depth - 1)
                    : new BoundingBox(west, floorY, north, west + part.depth - 1, floorY + part.height - 1, north + part.width - 1);
            return new Plan(part, box, facing);
        }

        int sizeX() { return box.getXSpan(); }
        int sizeZ() { return box.getZSpan(); }
    }

    /** Most a building's corners may differ in height before the site is rejected. */
    public static final int MAX_SLOPE = 5;
    /** Military sites are already checked as a whole (10 blocks), and terrain adaptation levels the rest. */
    public static final int MILITARY_SLOPE = 10;

    private SettlementLayout() {
    }

    // ------------------------------------------------------------ towns

    /**
     * A town: a main street running east-west, often a cross street, houses and shops along both sides,
     * at most one clinic and one police station. {@code ground} gives the first free y above solid ground;
     * anything at or below {@code seaLevel} counts as water and is skipped.
     */
    public static List<Plan> town(int cx, int cz, RandomSource random, IntBinaryOperator ground, int seaLevel) {
        List<Plan> plans = new ArrayList<>();
        int half = 24 + random.nextInt(17);
        boolean cross = random.nextFloat() < 0.6f;
        int crossHalf = 16 + random.nextInt(13);
        boolean[] unique = new boolean[2]; // clinic, police

        // Roads first, so buildings keep clear of them.
        for (int x = cx - half; x < cx + half; x += Part.ROAD.width) {
            addRoad(plans, x, cz - 2, Direction.SOUTH, ground, seaLevel);
        }
        if (cross) {
            for (int z = cz - crossHalf; z < cz + crossHalf; z += Part.ROAD.width) {
                if (z + Part.ROAD.width <= cz - 2 || z >= cz + 3) {
                    addRoad(plans, cx - 2, z, Direction.EAST, ground, seaLevel);
                }
            }
        }
        // Buildings along the main street: north side faces south (door toward the street) and vice versa.
        for (int side = -1; side <= 1; side += 2) {
            int x = cx - half;
            while (x < cx + half) {
                Part part = pickTownPart(random, unique);
                Direction facing = side < 0 ? Direction.NORTH : Direction.SOUTH;
                int north = side < 0 ? cz - 4 - part.depth : cz + 4;
                if (tryAdd(plans, part, x, north, facing, ground, seaLevel)) {
                    markUnique(part, unique);
                }
                x += part.width + 2 + random.nextInt(3);
            }
        }
        if (cross) {
            for (int side = -1; side <= 1; side += 2) {
                int z = cz - crossHalf;
                while (z < cz + crossHalf) {
                    Part part = pickTownPart(random, unique);
                    Direction facing = side < 0 ? Direction.WEST : Direction.EAST;
                    int west = side < 0 ? cx - 4 - part.depth : cx + 4;
                    if (tryAdd(plans, part, west, z, facing, ground, seaLevel)) {
                        markUnique(part, unique);
                    }
                    z += part.width + 2 + random.nextInt(3);
                }
            }
        }
        addCars(plans, random, 2 + random.nextInt(2));
        return plans;
    }

    // ------------------------------------------------------------ coastal hamlets

    /**
     * A hamlet: a short east-west lane with three to six small buildings (mostly houses, a shed or two,
     * sometimes a corner shop) and often a car. Meant for the coast, so new survivors find shelter and
     * basic loot near where they wash up; plots that fall in the sea are simply skipped.
     */
    public static List<Plan> hamlet(int cx, int cz, RandomSource random, IntBinaryOperator ground, int seaLevel) {
        List<Plan> plans = new ArrayList<>();
        int half = 12 + random.nextInt(9);
        for (int x = cx - half; x < cx + half; x += Part.ROAD.width) {
            addRoad(plans, x, cz - 2, Direction.SOUTH, ground, seaLevel);
        }
        int buildings = 0, max = 3 + random.nextInt(4);
        for (int side = -1; side <= 1 && buildings < max; side += 2) {
            int x = cx - half;
            while (x < cx + half && buildings < max) {
                int roll = random.nextInt(100);
                Part part = roll < 60 ? Part.HOUSE : roll < 85 ? Part.SHED : Part.SHOP;
                Direction facing = side < 0 ? Direction.NORTH : Direction.SOUTH;
                int north = side < 0 ? cz - 4 - part.depth : cz + 4;
                if (tryAdd(plans, part, x, north, facing, ground, seaLevel)) {
                    buildings++;
                }
                x += part.width + 2 + random.nextInt(4);
            }
        }
        addCars(plans, random, random.nextFloat() < 0.7f ? 1 : 0);
        return plans;
    }

    private static Part pickTownPart(RandomSource random, boolean[] unique) {
        int roll = random.nextInt(100);
        if (roll < 8 && !unique[0]) return Part.CLINIC;
        if (roll < 16 && !unique[1]) return Part.POLICE;
        if (roll < 30) return Part.SHOP;
        if (roll < 40) return Part.BARN;
        if (roll < 50) return Part.WORKSHOP;
        return Part.HOUSE;
    }

    private static void markUnique(Part part, boolean[] unique) {
        if (part == Part.CLINIC) unique[0] = true;
        if (part == Part.POLICE) unique[1] = true;
    }

    // ------------------------------------------------------------ military zones

    /**
     * A walled military compound (36x36) with a gate on the south side, two barracks, three tents and two
     * watchtowers. Empty if the site is in water or too uneven.
     */
    public static List<Plan> military(int cx, int cz, RandomSource random, IntBinaryOperator ground, int seaLevel) {
        int size = 36, half = size / 2;
        int minX = cx - half, minZ = cz - half, maxX = cx + half - 1, maxZ = cz + half - 1;
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (int x = minX; x <= maxX; x += 6) {
            for (int z = minZ; z <= maxZ; z += 6) {
                int y = ground.applyAsInt(x, z);
                lo = Math.min(lo, y);
                hi = Math.max(hi, y);
            }
        }
        if (lo <= seaLevel || hi - lo > 10) {
            return List.of();
        }
        List<Plan> plans = new ArrayList<>();
        // Walls: segments along each side; the gate is a gap in the middle of the south side.
        for (int x = minX; x + Part.WALL.width - 1 <= maxX; x += Part.WALL.width) {
            addWall(plans, x, minZ, Direction.SOUTH, ground);
            if (Math.abs(x + Part.WALL.width / 2 - cx) > 4) {
                addWall(plans, x, maxZ, Direction.SOUTH, ground);
            }
        }
        for (int z = minZ + 1; z + Part.WALL.width - 1 <= maxZ - 1; z += Part.WALL.width) {
            addWall(plans, minX, z, Direction.EAST, ground);
            addWall(plans, maxX, z, Direction.EAST, ground);
        }
        // The road in from the gate.
        addRoad(plans, cx - 2, maxZ - 7, Direction.EAST, ground, seaLevel);
        // Buildings: barracks along the north wall, tents in the middle, towers in two corners.
        tryAdd(plans, Part.BARRACKS, minX + 3, minZ + 3, Direction.NORTH, ground, seaLevel, MILITARY_SLOPE);
        tryAdd(plans, Part.BARRACKS, maxX - 2 - Part.BARRACKS.width, minZ + 3, Direction.NORTH, ground, seaLevel, MILITARY_SLOPE);
        for (int i = 0; i < 3; i++) {
            tryAdd(plans, Part.TENT, minX + 5 + i * 9, cz, Direction.SOUTH, ground, seaLevel, MILITARY_SLOPE);
        }
        tryAdd(plans, Part.TOWER, minX + 2, maxZ - 2 - Part.TOWER.depth, Direction.SOUTH, ground, seaLevel, MILITARY_SLOPE);
        tryAdd(plans, Part.TOWER, maxX - 1 - Part.TOWER.width, maxZ - 2 - Part.TOWER.depth, Direction.SOUTH, ground, seaLevel, MILITARY_SLOPE);
        addCars(plans, random, random.nextFloat() < 0.5f ? 1 : 0);
        return plans;
    }

    // ------------------------------------------------------------ helpers

    /**
     * Parks up to {@code count} cars on distinct road segments, along the road. A car's box sits inside its
     * segment (one block in from the edges), so it never overlaps a building.
     */
    static void addCars(List<Plan> plans, RandomSource random, int count) {
        List<Plan> roads = new ArrayList<>(plans.stream().filter(p -> p.part() == Part.ROAD).toList());
        for (int i = 0; i < count && !roads.isEmpty(); i++) {
            Plan road = roads.remove(random.nextInt(roads.size()));
            BoundingBox b = road.box();
            // An east-west segment holds a car pointing east-west (EAST box = long on x), and vice versa.
            Direction facing = road.facing().getAxis() == Direction.Axis.Z ? Direction.EAST : Direction.SOUTH;
            plans.add(Plan.at(Part.CAR, b.minX() + 1, b.minY(), b.minZ() + 1, facing));
        }
    }

    private static void addRoad(List<Plan> plans, int west, int north, Direction facing, IntBinaryOperator ground, int seaLevel) {
        Plan probe = Plan.at(Part.ROAD, west, 0, north, facing);
        int y = ground.applyAsInt(probe.box().getCenter().getX(), probe.box().getCenter().getZ());
        if (y > seaLevel) {
            plans.add(Plan.at(Part.ROAD, west, y - 1, north, facing));
        }
    }

    private static void addWall(List<Plan> plans, int west, int north, Direction facing, IntBinaryOperator ground) {
        Plan probe = Plan.at(Part.WALL, west, 0, north, facing);
        int y = ground.applyAsInt(probe.box().getCenter().getX(), probe.box().getCenter().getZ());
        plans.add(Plan.at(Part.WALL, west, y - 1, north, facing));
    }

    /** Adds a building if its site is dry, not too steep and clear of everything planned so far. */
    static boolean tryAdd(List<Plan> plans, Part part, int west, int north, Direction facing,
                          IntBinaryOperator ground, int seaLevel) {
        return tryAdd(plans, part, west, north, facing, ground, seaLevel, MAX_SLOPE);
    }

    static boolean tryAdd(List<Plan> plans, Part part, int west, int north, Direction facing,
                          IntBinaryOperator ground, int seaLevel, int maxSlope) {
        Plan probe = Plan.at(part, west, 0, north, facing);
        BoundingBox b = probe.box();
        int[] corners = {ground.applyAsInt(b.minX(), b.minZ()), ground.applyAsInt(b.maxX(), b.minZ()),
                ground.applyAsInt(b.minX(), b.maxZ()), ground.applyAsInt(b.maxX(), b.maxZ())};
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE, sum = 0;
        for (int y : corners) {
            lo = Math.min(lo, y);
            hi = Math.max(hi, y);
            sum += y;
        }
        if (lo <= seaLevel || hi - lo > maxSlope) {
            return false;
        }
        BoundingBox padded = b.inflatedBy(1);
        for (Plan other : plans) {
            if (horizontallyOverlap(padded, other.box())) {
                return false;
            }
        }
        int floor = Math.round(sum / 4f) - 1;
        plans.add(Plan.at(part, west, floor, north, facing));
        return true;
    }

    public static boolean horizontallyOverlap(BoundingBox a, BoundingBox b) {
        return a.minX() <= b.maxX() && a.maxX() >= b.minX() && a.minZ() <= b.maxZ() && a.maxZ() >= b.minZ();
    }
}
