package com.wasteline.gametest;

import java.util.List;
import java.util.function.IntBinaryOperator;

import com.wasteline.WastelineMod;
import com.wasteline.registry.WastelineDataMaps;
import com.wasteline.world.Coastline;
import com.wasteline.world.SettlementLayout;
import com.wasteline.world.SettlementNames;
import com.wasteline.world.SettlementLayout.Part;
import com.wasteline.world.SettlementLayout.Plan;
import com.wasteline.world.SettlementPiece;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Phase 10 GameTests: the coast world preset, and town and military zone layouts and buildings. */
final class WorldGameTests {
    private static final int SEA = 63;

    private WorldGameTests() {
    }

    static void registerAll() {
        WastelineGameTests.test("coastline_inland_coast_sea", WorldGameTests::coastline);
        WastelineGameTests.test("coast_world_data_is_registered", WorldGameTests::registered);
        WastelineGameTests.test("town_layout_on_flat_ground", WorldGameTests::townLayout);
        WastelineGameTests.test("no_towns_in_water_or_on_cliffs", WorldGameTests::badSites);
        WastelineGameTests.test("military_zone_layout", WorldGameTests::militaryLayout);
        WastelineGameTests.test("buildings_have_loot_point_furniture", WorldGameTests::buildingFurniture);
        WastelineGameTests.test("coastal_hamlet_layout", WorldGameTests::hamletLayout);
        WastelineGameTests.test("cars_park_on_roads", WorldGameTests::carsOnRoads);
        WastelineGameTests.test("found_cars_drivable_or_wrecked", WorldGameTests::foundCars);
        WastelineGameTests.test("city_is_big_with_multi_story_buildings", WorldGameTests::cityLayout);
        WastelineGameTests.test("apartment_has_three_floors_and_a_ladder", WorldGameTests::apartmentFloors);
        WastelineGameTests.test("signs_show_the_place_name", WorldGameTests::signText);
        WastelineGameTests.test("roads_join_towns_along_their_streets", WorldGameTests::roads);
    }

    private static void coastline(GameTestHelper h) {
        double w = 256, wobble = 160, wave = 2400;
        h.assertTrue(Coastline.value(0, w, wobble, wave, 0, -2000) == -1.0, "far north is inland");
        h.assertTrue(Coastline.value(0, w, wobble, wave, 0, 2000) == 1.0, "far south is sea");
        for (int x = -10_000; x <= 10_000; x += 137) {
            double z = Coastline.coastZAt(0, wobble, wave, x);
            h.assertTrue(Math.abs(z) <= wobble + 1e-9, "the coast stays within its wobble");
            h.assertTrue(Math.abs(Coastline.value(0, w, wobble, wave, x, z)) < 1e-9, "the coast line is 0");
        }
        h.succeed();
    }

    private static void registered(GameTestHelper h) {
        var access = h.getLevel().registryAccess();
        h.assertTrue(access.lookupOrThrow(Registries.WORLD_PRESET)
                .get(ResourceKey.create(Registries.WORLD_PRESET, WastelineMod.id("the_coast"))).isPresent(), "world preset");
        h.assertTrue(access.lookupOrThrow(Registries.NOISE_SETTINGS)
                .get(ResourceKey.create(Registries.NOISE_SETTINGS, WastelineMod.id("coast"))).isPresent(), "noise settings");
        h.assertTrue(access.lookupOrThrow(Registries.DENSITY_FUNCTION)
                .get(ResourceKey.create(Registries.DENSITY_FUNCTION, WastelineMod.id("coast/continents"))).isPresent(), "continents");
        for (String s : List.of("town", "military_zone", "coastal_hamlet", "spawn_town")) {
            h.assertTrue(access.lookupOrThrow(Registries.STRUCTURE)
                    .get(ResourceKey.create(Registries.STRUCTURE, WastelineMod.id(s))).isPresent(), "structure " + s);
        }
        h.succeed();
    }

    private static long count(List<Plan> plans, Part part) {
        return plans.stream().filter(p -> p.part() == part).count();
    }

    private static void noOverlaps(GameTestHelper h, List<Plan> plans) {
        for (int i = 0; i < plans.size(); i++) {
            for (int j = i + 1; j < plans.size(); j++) {
                Plan a = plans.get(i), b = plans.get(j);
                if (a.part().isBuilding() || b.part().isBuilding()) {
                    h.assertFalse(SettlementLayout.horizontallyOverlap(a.box(), b.box()),
                            a.part() + " overlaps " + b.part());
                }
            }
        }
    }

    private static void townLayout(GameTestHelper h) {
        IntBinaryOperator flat = (x, z) -> 70;
        for (long seed = 0; seed < 20; seed++) {
            List<Plan> plans = SettlementLayout.town(0, 0, RandomSource.create(seed), flat, SEA);
            long buildings = plans.stream().filter(p -> p.part().isBuilding()).count();
            h.assertTrue(buildings >= 6, "a town on flat ground has buildings (" + buildings + ")");
            h.assertTrue(count(plans, Part.STREET) >= 6, "a town has paved streets");
            h.assertTrue(count(plans, Part.CLINIC) <= 1 && count(plans, Part.POLICE) <= 1, "one clinic and police station at most");
            noOverlaps(h, plans);
            for (Plan p : plans) {
                h.assertTrue(p.box().minY() == 69, "on flat ground every floor replaces the surface block");
            }
        }
        h.succeed();
    }

    private static void badSites(GameTestHelper h) {
        h.assertTrue(SettlementLayout.town(0, 0, RandomSource.create(1), (x, z) -> SEA, SEA).isEmpty(),
                "nothing is built on water");
        List<Plan> cliff = SettlementLayout.town(0, 0, RandomSource.create(1), (x, z) -> 70 + x, SEA);
        h.assertTrue(cliff.stream().noneMatch(p -> p.part().isBuilding()), "no buildings on a steep slope");
        h.assertTrue(SettlementLayout.military(0, 0, RandomSource.create(1), (x, z) -> 70 + (x + z) / 2, SEA).isEmpty(),
                "no military zone on uneven ground");
        h.succeed();
    }

    private static void militaryLayout(GameTestHelper h) {
        List<Plan> plans = SettlementLayout.military(0, 0, RandomSource.create(7), (x, z) -> 80, SEA);
        h.assertTrue(count(plans, Part.BARRACKS) == 2 && count(plans, Part.TENT) == 3 && count(plans, Part.TOWER) == 2,
                "two barracks, three tents, two towers");
        h.assertTrue(count(plans, Part.WALL) >= 18, "walled all round (" + count(plans, Part.WALL) + " segments)");
        noOverlaps(h, plans);
        // Bumpy ground (up to 7 blocks of difference) still gets every building; terrain adaptation levels it.
        List<Plan> bumpy = SettlementLayout.military(0, 0, RandomSource.create(7), (x, z) -> 70 + ((x * 7 + z * 13) & 7), SEA);
        h.assertTrue(bumpy.stream().filter(p -> p.part().isBuilding()).count() == 7,
                "all seven military buildings on bumpy ground");
        int gateZ = 17; // the south wall row
        h.assertTrue(plans.stream().noneMatch(p -> p.part() == Part.WALL && p.box().minZ() == gateZ
                && p.box().minX() <= 0 && p.box().maxX() >= 0), "a gate in the middle of the south wall");
        h.succeed();
    }

    private static void cityLayout(GameTestHelper h) {
        for (long seed = 0; seed < 10; seed++) {
            List<Plan> city = SettlementLayout.town(0, 0, RandomSource.create(seed), (x, z) -> 70, SEA, true, "Testhaven");
            long buildings = city.stream().filter(p -> p.part().isBuilding()).count();
            long tall = city.stream().filter(p -> p.part().floors > 1).count();
            h.assertTrue(buildings >= 20, "a city has many buildings (" + buildings + ")");
            h.assertTrue(tall >= 6, "a city has many multi-story buildings (" + tall + ")");
            h.assertTrue(count(city, Part.SIGN) == 2 && city.stream().filter(p -> p.part() == Part.SIGN)
                    .allMatch(p -> p.label().equals("Testhaven")), "a name sign at each end of the main street");
            h.assertTrue(count(city, Part.SUPERMARKET) <= 1, "at most one supermarket");
            noOverlaps(h, city);
        }
        String a = SettlementNames.name(42L, 100, 200), b = SettlementNames.name(42L, 100, 200);
        h.assertTrue(a.equals(b) && !a.isEmpty() && Character.isUpperCase(a.charAt(0)), "names are stable (" + a + ")");
        java.util.Set<String> names = new java.util.HashSet<>();
        for (int i = 0; i < 50; i++) {
            names.add(SettlementNames.name(42L, i * 448, i * 97));
        }
        h.assertTrue(names.size() > 30, "names vary (" + names.size() + " different of 50)");
        h.succeed();
    }

    private static void apartmentFloors(GameTestHelper h) {
        BlockPos origin = h.absolutePos(new BlockPos(0, 1, 0));
        SettlementPiece flat = new SettlementPiece(Plan.at(Part.APARTMENT, origin.getX(), origin.getY(), origin.getZ(), Direction.SOUTH));
        flat.postProcess(h.getLevel(), h.getLevel().structureManager(), h.getLevel().getChunkSource().getGenerator(),
                h.getLevel().getRandom(), BoundingBox.infinite(), h.getLevel().getChunkAt(origin).getPos(), origin);
        int ladders = 0, beds = 0;
        BoundingBox b = flat.getBoundingBox();
        for (BlockPos p : BlockPos.betweenClosed(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ())) {
            var s = h.getLevel().getBlockState(p);
            if (s.is(Blocks.LADDER)) ladders++;
            if (s.is(BlockTags.BEDS)) beds++;
        }
        h.assertTrue(ladders == 2 * SettlementLayout.STOREY, "a ladder runs up to the top floor (" + ladders + ")");
        h.assertTrue(beds == 3 * 2 * 2, "two flats with a bed on each of three floors (" + beds + " bed blocks)");
        int storey = SettlementLayout.STOREY;
        h.assertTrue(!h.getLevel().getBlockState(flat.worldPos(5, 2 * storey, 5)).isAir(), "the top floor has a floor");
        h.succeed();
    }

    private static void signText(GameTestHelper h) {
        BlockPos at = h.absolutePos(new BlockPos(1, 1, 1));
        SettlementPiece sign = new SettlementPiece(Plan.at(Part.SIGN, at.getX(), at.getY(), at.getZ(), Direction.SOUTH, "Saltwick|Pop. 0"));
        sign.postProcess(h.getLevel(), h.getLevel().structureManager(), h.getLevel().getChunkSource().getGenerator(),
                h.getLevel().getRandom(), BoundingBox.infinite(), h.getLevel().getChunkAt(at).getPos(), at);
        BlockPos top = sign.worldPos(0, 2, 0);
        h.assertTrue(h.getLevel().getBlockEntity(top) instanceof net.minecraft.world.level.block.entity.SignBlockEntity s
                && s.getFrontText().getMessage(0, false).getString().equals("Saltwick")
                && s.getFrontText().getMessage(1, false).getString().equals("Pop. 0"), "the sign reads the place name");
        h.succeed();
    }

    private static void roads(GameTestHelper h) {
        // Towns on a 28-chunk grid (448 blocks); a flat dry world.
        int spacing = 28;
        com.wasteline.world.RoadPlanner.TownGrid grid = (a, b) -> new int[] {a * 448 + 136, b * 448 + 200};
        java.util.function.IntBinaryOperator flat = (x, z) -> 70;
        // The east road from town (1,1) at (584, 648) runs along z = 648 toward town (2,1) at (1032, 648).
        List<Plan> mid = com.wasteline.world.RoadPlanner.tilesInChunk(800 >> 4, 648 >> 4, spacing, grid, flat, SEA, 100);
        h.assertTrue(mid.stream().anyMatch(t -> t.box().minZ() == 646 && t.box().maxZ() == 650),
                "a road runs along the main-street line between two towns");
        // Inside a town, only tiles on its street lines: none cut across its houses.
        for (int cx = 584 - 64; cx <= 584 + 64; cx += 16) {
            for (int cz = 648 - 24; cz <= 648 + 24; cz += 16) {
                for (Plan t : com.wasteline.world.RoadPlanner.tilesInChunk(cx >> 4, cz >> 4, spacing, grid, flat, SEA, 100)) {
                    boolean mainLine = t.box().minZ() + 2 == 648, crossLine = t.box().minX() + 2 == 584;
                    h.assertTrue(mainLine || crossLine || Math.abs(t.box().getCenter().getX() - 584) > 72
                            || Math.abs(t.box().getCenter().getZ() - 648) > 26, "no road tiles across a town's houses");
                }
            }
        }
        h.assertTrue(com.wasteline.world.RoadPlanner.tilesInChunk(800 >> 4, 648 >> 4, spacing, grid, (x, z) -> SEA, SEA, 100).isEmpty(),
                "no roads over water");
        h.assertTrue(com.wasteline.world.RoadPlanner.tilesInChunk(0, 0, spacing, (a, b) -> new int[] {a * 448, b * 448}, flat, SEA, 100)
                .isEmpty(), "no roads right at world spawn (the spawn city has its own streets)");
        h.succeed();
    }

    private static void hamletLayout(GameTestHelper h) {
        for (long seed = 0; seed < 20; seed++) {
            List<Plan> plans = SettlementLayout.hamlet(0, 0, RandomSource.create(seed), (x, z) -> 66, SEA);
            long buildings = plans.stream().filter(p -> p.part().isBuilding()).count();
            h.assertTrue(buildings >= 3 && buildings <= 6, "a hamlet has 3-6 buildings (" + buildings + ")");
            h.assertTrue(count(plans, Part.ROAD) >= 3, "a hamlet has a lane");
            h.assertTrue(count(plans, Part.CLINIC) == 0 && count(plans, Part.POLICE) == 0, "no clinic or police in a hamlet");
            noOverlaps(h, plans);
        }
        // On the shore: plots in the sea (south half) are skipped, the inland ones are built.
        List<Plan> shore = SettlementLayout.hamlet(0, 0, RandomSource.create(3), (x, z) -> z > 2 ? SEA : 66, SEA);
        h.assertTrue(shore.stream().filter(p -> p.part().isBuilding()).allMatch(p -> p.box().maxZ() < 0), "nothing is built in the sea");
        h.succeed();
    }

    private static void carsOnRoads(GameTestHelper h) {
        for (long seed = 0; seed < 20; seed++) {
            List<Plan> plans = SettlementLayout.town(0, 0, RandomSource.create(seed), (x, z) -> 70, SEA);
            long cars = count(plans, Part.CAR);
            h.assertTrue(cars >= 2 && cars <= 3, "a town has 2-3 cars (" + cars + ")");
            for (Plan car : plans) {
                if (car.part() != Part.CAR) continue;
                h.assertTrue(plans.stream().anyMatch(r -> r.part().isRoad() && r.box().minX() <= car.box().minX()
                        && r.box().maxX() >= car.box().maxX() && r.box().minZ() <= car.box().minZ() && r.box().maxZ() >= car.box().maxZ()
                        && r.box().minY() == car.box().minY()), "every car sits on a road segment");
            }
        }
        h.succeed();
    }

    private static void foundCars(GameTestHelper h) {
        int wrecksWithParts = 0;
        for (long seed = 0; seed < 200; seed++) {
            var drivable = com.wasteline.vehicle.CarRules.found(true, RandomSource.create(seed));
            h.assertTrue(com.wasteline.vehicle.CarRules.ready(com.wasteline.vehicle.CarRules.Parts.of(drivable.parts()), drivable.fuel())
                    && com.wasteline.vehicle.CarRules.Parts.of(drivable.parts()).radiator(), "a drivable car has every part and fuel");
            var wreck = com.wasteline.vehicle.CarRules.found(false, RandomSource.create(seed));
            h.assertFalse(com.wasteline.vehicle.CarRules.Parts.of(wreck.parts()).canDrive(), "a wreck never runs as found");
            h.assertTrue(wreck.fuel() <= 2f, "a wreck has at most 2 L");
            if (!wreck.parts().isEmpty()) wrecksWithParts++;
        }
        h.assertTrue(wrecksWithParts > 150, "most wrecks still hold some parts to salvage");
        h.succeed();
    }

    private static void buildingFurniture(GameTestHelper h) {
        for (Part part : List.of(Part.HOUSE, Part.CLINIC, Part.POLICE, Part.BARRACKS, Part.TENT, Part.TOWER)) {
            h.assertTrue(Blocks.AIR.defaultBlockState().getBlock() != SettlementPiece.markerFor(part)
                    && SettlementPiece.markerFor(part).builtInRegistryHolder().getData(WastelineDataMaps.LOOT_POINT) != null,
                    part + " has a loot point block");
        }
        // Build a house in the test area and look inside.
        BlockPos origin = h.absolutePos(new BlockPos(0, 1, 0));
        SettlementPiece house = new SettlementPiece(Plan.at(Part.HOUSE, origin.getX(), origin.getY(), origin.getZ(), Direction.SOUTH));
        BoundingBox everywhere = BoundingBox.infinite();
        house.postProcess(h.getLevel(), h.getLevel().structureManager(), h.getLevel().getChunkSource().getGenerator(),
                h.getLevel().getRandom(), everywhere, h.getLevel().getChunkAt(origin).getPos(), origin);
        int chests = 0, beds = 0, doors = 0;
        for (BlockPos p : BlockPos.betweenClosed(house.getBoundingBox().minX(), house.getBoundingBox().minY(),
                house.getBoundingBox().minZ(), house.getBoundingBox().maxX(), house.getBoundingBox().maxY(), house.getBoundingBox().maxZ())) {
            var state = h.getLevel().getBlockState(p);
            if (state.is(Blocks.CHEST)) chests++;
            if (state.is(BlockTags.BEDS)) beds++;
            if (state.is(BlockTags.DOORS)) doors++;
        }
        h.assertTrue(chests == 1 && beds == 2 && doors == 2, "a house has a chest, a bed and a door (" + chests + "/" + beds + "/" + doors + ")");
        h.assertTrue(h.getLevel().getBlockState(house.worldPos(4, 0, 3)).is(Blocks.OAK_PLANKS), "a wooden floor");
        h.succeed();
    }
}
