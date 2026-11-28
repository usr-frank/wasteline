package com.wasteline.world;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntBinaryOperator;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Pure planner for cities, towns, hamlets and military zones: where each building, street, sign and wall
 * segment goes and at what height. Works from a ground-height function, so GameTests can plan on made-up
 * terrain.
 */
public final class SettlementLayout {

    /** Floor-to-floor height of multi-story buildings (a floor slab plus four blocks of room). */
    public static final int STOREY = 5;

    /**
     * Everything a settlement is made of. Sizes are local: x = width (door side), z = depth, y = height;
     * buildings with several floors are {@code floors * STOREY + 1} high.
     */
    public enum Part {
        HOUSE(9, 6, 7), SHOP(11, 6, 8), CLINIC(11, 6, 9), POLICE(12, 6, 9), BARN(12, 8, 10), WORKSHOP(10, 6, 8),
        TOWNHOUSE(9, 2 * STOREY + 1, 9, 2), APARTMENT(13, 3 * STOREY + 1, 11, 3), SUPERMARKET(17, 7, 13),
        BARRACKS(14, 6, 8), TENT(6, 4, 5), TOWER(5, 11, 5), SHED(6, 5, 5),
        ROAD(8, 4, 5), STREET(8, 4, 5), WALL(6, 4, 1), CAR(3, 2, 5), SIGN(1, 3, 1);

        public final int width, height, depth, floors;

        Part(int width, int height, int depth) {
            this(width, height, depth, 1);
        }

        Part(int width, int height, int depth, int floors) {
            this.width = width;
            this.height = height;
            this.depth = depth;
            this.floors = floors;
        }

        public boolean isBuilding() {
            return this != ROAD && this != STREET && this != WALL && this != CAR && this != SIGN;
        }

        public boolean isRoad() {
            return this == ROAD || this == STREET;
        }
    }

    /**
     * One piece: kind, world box (the floor is the box's lowest layer), which way it faces, and a label
     * (a sign's text, lines split by "|"; empty for everything else).
     */
    public record Plan(Part part, BoundingBox box, Direction facing, String label) {
        public static Plan at(Part part, int west, int floorY, int north, Direction facing) {
            return at(part, west, floorY, north, facing, "");
        }

        public static Plan at(Part part, int west, int floorY, int north, Direction facing, String label) {
            BoundingBox box = facing.getAxis() == Direction.Axis.Z
                    ? new BoundingBox(west, floorY, north, west + part.width - 1, floorY + part.height - 1, north + part.depth - 1)
                    : new BoundingBox(west, floorY, north, west + part.depth - 1, floorY + part.height - 1, north + part.width - 1);
            return new Plan(part, box, facing, label);
        }
    }

    /** Most a building's corners may differ in height before the site is rejected. */
    public static final int MAX_SLOPE = 5;
    /** Military sites are already checked as a whole (10 blocks), and terrain adaptation levels the rest. */
    public static final int MILITARY_SLOPE = 10;

    private SettlementLayout() {
    }

    // ------------------------------------------------------------ cities and towns

    public static List<Plan> town(int cx, int cz, RandomSource random, IntBinaryOperator ground, int seaLevel) {
        return town(cx, cz, random, ground, seaLevel, false, "");
    }

    /**
     * A town (or, with {@code city}, a much bigger city with more multi-story buildings): a paved main street
     * running east-west and a cross street running north-south through the centre, both with sidewalks,
     * buildings along both sides, at most one clinic, police station and supermarket, cars in the streets
     * and a name sign at each end of the main street. {@code ground} gives the first free y above solid
     * ground; anything at or below {@code seaLevel} counts as water and is skipped.
     */
    public static List<Plan> town(int cx, int cz, RandomSource random, IntBinaryOperator ground, int seaLevel,
                                  boolean city, String name) {
        List<Plan> plans = new ArrayList<>();
        int half = city ? 44 + random.nextInt(17) : 24 + random.nextInt(17);
        // A city also has a back street north and south of the main street, each lined with buildings.
        int back = BACK_STREET_OFFSET;
        int backHalf = half - 12;
        int crossHalf = city ? back + 6 : 16 + random.nextInt(13);
        boolean[] unique = new boolean[3]; // clinic, police, supermarket

        // Streets first, so buildings keep clear of them. Roads between towns join the main and cross streets.
        int lastX = streetAlongX(plans, cz, cx - half, cx + half, ground, seaLevel);
        if (city) {
            streetAlongX(plans, cz - back, cx - backHalf, cx + backHalf, ground, seaLevel);
            streetAlongX(plans, cz + back, cx - backHalf, cx + backHalf, ground, seaLevel);
        }
        for (int z = cz - crossHalf; z < cz + crossHalf; z += Part.STREET.width) {
            Plan probe = Plan.at(Part.STREET, cx - 2, 0, z, Direction.EAST);
            if (plans.stream().noneMatch(p -> p.part().isRoad() && horizontallyOverlap(p.box(), probe.box()))) {
                addRoad(plans, Part.STREET, cx - 2, z, Direction.EAST, ground, seaLevel);
            }
        }
        // Name signs where the main street actually begins and ends (its planned ends may be in the sea).
        int firstBuilt = plans.stream().filter(p -> p.part() == Part.STREET && p.box().minZ() == cz - 2)
                .mapToInt(p -> p.box().minX()).min().orElse(cx - half);
        int lastBuilt = plans.stream().filter(p -> p.part() == Part.STREET && p.box().minZ() == cz - 2)
                .mapToInt(p -> p.box().maxX()).max().orElse(lastX + Part.STREET.width - 1);
        addSign(plans, firstBuilt - 2, cz - 4, Direction.EAST, name, ground, seaLevel);
        addSign(plans, lastBuilt + 2, cz + 4, Direction.WEST, name, ground, seaLevel);
        // Buildings: both sides of every east-west street (doors toward it), then both sides of the cross street.
        rowAlongX(plans, random, unique, city, cz, cx - half, cx + half, ground, seaLevel);
        if (city) {
            rowAlongX(plans, random, unique, true, cz - back, cx - backHalf, cx + backHalf, ground, seaLevel);
            rowAlongX(plans, random, unique, true, cz + back, cx - backHalf, cx + backHalf, ground, seaLevel);
        }
        for (int side = -1; side <= 1; side += 2) {
            int z = cz - crossHalf;
            while (z < cz + crossHalf) {
                Part part = pickTownPart(random, unique, city);
                Direction facing = side < 0 ? Direction.WEST : Direction.EAST;
                int west = side < 0 ? cx - 4 - part.depth : cx + 4;
                if (tryAdd(plans, part, west, z, facing, ground, seaLevel, slopeFor(part))) {
                    markUnique(part, unique);
                }
                z += part.width + 2 + random.nextInt(3);
            }
        }
        addCars(plans, random, city ? 5 + random.nextInt(4) : 2 + random.nextInt(2));
        return plans;
    }

    /** How far a city's back streets are from its main street: room for two rows of buildings back to back. */
    public static final int BACK_STREET_OFFSET = 36;

    /** Paved street tiles along z = line from x0 to x1; returns the start x of the last tile. */
    private static int streetAlongX(List<Plan> plans, int line, int x0, int x1, IntBinaryOperator ground, int seaLevel) {
        int last = x0;
        for (int x = x0; x < x1; x += Part.STREET.width) {
            addRoad(plans, Part.STREET, x, line - 2, Direction.SOUTH, ground, seaLevel);
            last = x;
        }
        return last;
    }

    /** Buildings on both sides of the east-west street at z = line: north side faces south, and vice versa. */
    private static void rowAlongX(List<Plan> plans, RandomSource random, boolean[] unique, boolean city, int line,
                                  int x0, int x1, IntBinaryOperator ground, int seaLevel) {
        for (int side = -1; side <= 1; side += 2) {
            int x = x0;
            while (x < x1) {
                Part part = pickTownPart(random, unique, city);
                Direction facing = side < 0 ? Direction.NORTH : Direction.SOUTH;
                int north = side < 0 ? line - 4 - part.depth : line + 4;
                if (tryAdd(plans, part, x, north, facing, ground, seaLevel, slopeFor(part))) {
                    markUnique(part, unique);
                }
                x += part.width + 2 + random.nextInt(3);
            }
        }
    }

    private static Part pickTownPart(RandomSource random, boolean[] unique, boolean city) {
        int roll = random.nextInt(100);
        if (roll < 7 && !unique[0]) return Part.CLINIC;
        if (roll < 14 && !unique[1]) return Part.POLICE;
        if (roll < (city ? 21 : 18) && !unique[2]) return Part.SUPERMARKET;
        if (city) {
            if (roll < 45) return Part.APARTMENT;
            if (roll < 65) return Part.TOWNHOUSE;
            if (roll < 77) return Part.SHOP;
            if (roll < 82) return Part.WORKSHOP;
            return Part.HOUSE;
        }
        if (roll < 26) return Part.TOWNHOUSE;
        if (roll < 31) return Part.APARTMENT;
        if (roll < 43) return Part.SHOP;
        if (roll < 51) return Part.BARN;
        if (roll < 59) return Part.WORKSHOP;
        return Part.HOUSE;
    }

    private static void markUnique(Part part, boolean[] unique) {
        if (part == Part.CLINIC) unique[0] = true;
        if (part == Part.POLICE) unique[1] = true;
        if (part == Part.SUPERMARKET) unique[2] = true;
    }

    /** Big buildings may stand on slightly steeper plots: terrain adaptation levels the ground under them. */
    private static int slopeFor(Part part) {
        return part.width >= 13 ? MAX_SLOPE + 2 : MAX_SLOPE;
    }

    // ------------------------------------------------------------ coastal hamlets

    public static List<Plan> hamlet(int cx, int cz, RandomSource random, IntBinaryOperator ground, int seaLevel) {
        return hamlet(cx, cz, random, ground, seaLevel, "");
    }

    /**
     * A hamlet: a short gravel lane with three to six small buildings (mostly houses, a shed or two,
     * sometimes a corner shop or townhouse), often a car, and a name sign. Meant for the coast, so new
     * survivors find shelter and basic loot near where they wash up; plots in the sea are simply skipped.
     */
    public static List<Plan> hamlet(int cx, int cz, RandomSource random, IntBinaryOperator ground, int seaLevel, String name) {
        List<Plan> plans = new ArrayList<>();
        int half = 12 + random.nextInt(9);
        for (int x = cx - half; x < cx + half; x += Part.ROAD.width) {
            addRoad(plans, Part.ROAD, x, cz - 2, Direction.SOUTH, ground, seaLevel);
        }
        addSign(plans, cx - half - 2, cz - 4, Direction.EAST, name, ground, seaLevel);
        int buildings = 0, max = 3 + random.nextInt(4);
        for (int side = -1; side <= 1 && buildings < max; side += 2) {
            int x = cx - half;
            while (x < cx + half && buildings < max) {
                int roll = random.nextInt(100);
                Part part = roll < 55 ? Part.HOUSE : roll < 78 ? Part.SHED : roll < 90 ? Part.TOWNHOUSE : Part.SHOP;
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

    // ------------------------------------------------------------ military zones

    /**
     * A walled military compound (36x36) with a gate on the south side and a warning sign, two barracks,
     * three tents and two watchtowers. Empty if the site is in water or too uneven.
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
        // The road in from the gate, and a warning sign outside it.
        addRoad(plans, Part.ROAD, cx - 2, maxZ - 7, Direction.EAST, ground, seaLevel);
        addSign(plans, cx + 4, maxZ + 2, Direction.NORTH, "RESTRICTED AREA|Military zone|Keep out", ground, seaLevel);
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
        List<Plan> roads = new ArrayList<>(plans.stream().filter(p -> p.part().isRoad()).toList());
        for (int i = 0; i < count && !roads.isEmpty(); i++) {
            Plan road = roads.remove(random.nextInt(roads.size()));
            BoundingBox b = road.box();
            // An east-west segment holds a car pointing east-west (EAST box = long on x), and vice versa.
            Direction facing = road.facing().getAxis() == Direction.Axis.Z ? Direction.EAST : Direction.SOUTH;
            plans.add(Plan.at(Part.CAR, b.minX() + 1, b.minY(), b.minZ() + 1, facing));
        }
    }

    private static void addRoad(List<Plan> plans, Part kind, int west, int north, Direction facing,
                                IntBinaryOperator ground, int seaLevel) {
        Plan probe = Plan.at(kind, west, 0, north, facing);
        int y = ground.applyAsInt(probe.box().getCenter().getX(), probe.box().getCenter().getZ());
        if (y > seaLevel) {
            plans.add(Plan.at(kind, west, y - 1, north, facing));
        }
    }

    /** A sign post on dry ground; {@code facing} is the way its text faces. No sign for an empty label. */
    private static void addSign(List<Plan> plans, int x, int z, Direction facing, String label,
                                IntBinaryOperator ground, int seaLevel) {
        int y = ground.applyAsInt(x, z);
        if (!label.isEmpty() && y > seaLevel) {
            plans.add(Plan.at(Part.SIGN, x, y - 1, z, facing, label));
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
