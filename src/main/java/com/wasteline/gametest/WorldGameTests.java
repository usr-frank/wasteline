package com.wasteline.gametest;

import java.util.List;
import java.util.function.IntBinaryOperator;

import com.wasteline.WastelineMod;
import com.wasteline.registry.WastelineDataMaps;
import com.wasteline.world.Coastline;
import com.wasteline.world.SettlementLayout;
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
        for (String s : List.of("town", "military_zone")) {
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
            h.assertTrue(count(plans, Part.ROAD) >= 6, "a town has a street");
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
