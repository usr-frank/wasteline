package com.wasteline.gametest;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.wasteline.WastelineMod;
import com.wasteline.registry.WastelineItems;
import com.wasteline.scarcity.LootLedger;
import com.wasteline.scarcity.ScarcityData;
import com.wasteline.scarcity.ScarcityData.LootType;
import com.wasteline.scarcity.ScarcityEngine;
import com.wasteline.scarcity.ScarcityEvents;
import com.wasteline.scarcity.SpawnPoints;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/**
 * Phase 4 GameTests. The engine runs against a fake world (positions, players, entities) so
 * the rules can be checked exactly; the performance test uses the real level for tier, load
 * and player checks with 2,000 spawn points.
 */
final class ScarcityGameTests {
    private ScarcityGameTests() {
    }

    static void registerAll() {
        WastelineGameTests.test("loot_counts_move_to_nominal", ScarcityGameTests::countsMoveToNominal);
        WastelineGameTests.test("loot_restocks_after_pickup", ScarcityGameTests::restocksAfterPickup);
        WastelineGameTests.test("loot_below_min_restocks_at_once", ScarcityGameTests::belowMinRestocksAtOnce);
        WastelineGameTests.test("loot_never_spawns_near_players", ScarcityGameTests::exclusion);
        WastelineGameTests.test("loot_despawns_after_lifetime", ScarcityGameTests::lifetime);
        WastelineGameTests.test("loot_respects_tiers_and_usage", ScarcityGameTests::tiersAndUsage);
        WastelineGameTests.test("loot_engine_under_2ms_with_2000_points", ScarcityGameTests::performance);
        WastelineGameTests.test("spawn_points_found_from_marker_blocks", ScarcityGameTests::discovery);
        WastelineGameTests.test("scarcity_data_loads", ScarcityGameTests::dataLoads);
        WastelineGameTests.test("loot_types_never_starve_each_other", ScarcityGameTests::noStarvation);
    }

    /** A world the tests fully control. */
    static class FakeWorld implements ScarcityEngine.LootWorld {
        long time;
        final RandomSource random = RandomSource.create(99);
        final Set<UUID> alive = new HashSet<>();
        BlockPos player;
        int tier = 1;
        int discarded;

        @Override public long gameTime() { return time; }
        @Override public RandomSource random() { return random; }
        @Override public boolean isLoaded(BlockPos pos) { return true; }
        @Override public boolean nearPlayer(BlockPos pos, int radius) {
            return player != null && player.distSqr(pos) <= (double) radius * radius;
        }
        @Override public int tier(BlockPos pos) { return tier; }
        @Override public UUID spawn(BlockPos pos, ItemStack stack, Identifier type, long expiresAt) {
            UUID id = UUID.randomUUID();
            alive.add(id);
            return id;
        }
        @Override public boolean exists(UUID entity, BlockPos pos) { return alive.contains(entity); }
        @Override public void discard(UUID entity, BlockPos pos) { alive.remove(entity); discarded++; }
    }

    private static final Identifier TYPE = WastelineMod.id("test/bandage");

    private static LootType type(int nominal, int min, int lifetime, int restock, List<String> usage, List<Integer> tiers) {
        return new LootType(new net.minecraft.world.item.ItemStackTemplate(WastelineItems.BANDAGE.get()), nominal, min, lifetime, restock, usage, tiers, 1, 1);
    }

    private static SpawnPoints points(int count, int spacing, BlockPos origin, String usage) {
        SpawnPoints p = new SpawnPoints();
        for (int i = 0; i < count; i++) {
            p.add(origin.offset((i % 50) * spacing, 0, (i / 50) * spacing), List.of(usage));
        }
        return p;
    }

    private static final ScarcityEngine.Budget BUDGET = new ScarcityEngine.Budget(8, 64, 4, 48, 1.0);

    private static void run(FakeWorld w, LootLedger ledger, SpawnPoints p, Map<Identifier, LootType> types, int ticks) {
        for (int i = 0; i < ticks; i++) {
            w.time++;
            ScarcityEngine.tick(w, ledger, p, types, BUDGET);
        }
    }

    private static void countsMoveToNominal(GameTestHelper h) {
        FakeWorld w = new FakeWorld();
        w.time = 100_000;
        LootLedger ledger = new LootLedger();
        LootType t = type(20, 5, 3600, 60, List.of("medic"), List.of(1));
        Map<Identifier, LootType> types = Map.of(TYPE, t);
        // Within one restock window (60 s = 1200 ticks) per batch, the count must climb to nominal.
        int batches = (int) Math.ceil(20.0 / BUDGET.maxSpawnsPerRestock());
        run(w, ledger, points(200, 3, BlockPos.ZERO, "medic"), types, batches * t.restockSeconds() * 20 + 20);
        h.assertTrue(ledger.count(TYPE) == t.nominal(), "count reaches nominal: " + ledger.count(TYPE));
        run(w, ledger, points(200, 3, BlockPos.ZERO, "medic"), types, 2000);
        h.assertTrue(ledger.count(TYPE) == t.nominal(), "count never exceeds nominal: " + ledger.count(TYPE));
        h.succeed();
    }

    private static void restocksAfterPickup(GameTestHelper h) {
        FakeWorld w = new FakeWorld();
        w.time = 100_000;
        LootLedger ledger = new LootLedger();
        SpawnPoints p = points(200, 3, BlockPos.ZERO, "medic");
        LootType t = type(8, 0, 3600, 30, List.of("medic"), List.of(1));
        Map<Identifier, LootType> types = Map.of(TYPE, t);
        run(w, ledger, p, types, 4 * 30 * 20);
        h.assertTrue(ledger.count(TYPE) == 8, "stocked to nominal first");
        w.alive.clear(); // survivors pick everything up
        run(w, ledger, p, types, 200);
        h.assertTrue(ledger.count(TYPE) < 8, "picked-up loot leaves the books");
        run(w, ledger, p, types, 4 * 30 * 20);
        h.assertTrue(ledger.count(TYPE) == 8, "the engine restocks within the restock windows: " + ledger.count(TYPE));
        h.succeed();
    }

    private static void belowMinRestocksAtOnce(GameTestHelper h) {
        FakeWorld w = new FakeWorld();
        w.time = 100_000;
        LootLedger ledger = new LootLedger();
        LootType t = type(10, 6, 3600, 1_000_000, List.of("medic"), List.of(1)); // restock timer effectively never
        run(w, ledger, points(100, 3, BlockPos.ZERO, "medic"), Map.of(TYPE, t), 20);
        h.assertTrue(ledger.count(TYPE) >= t.min(), "below min, loot spawns without waiting for the restock timer");
        h.succeed();
    }

    private static void exclusion(GameTestHelper h) {
        FakeWorld w = new FakeWorld();
        w.time = 100_000;
        w.player = BlockPos.ZERO;
        LootLedger ledger = new LootLedger();
        LootType t = type(10, 10, 3600, 0, List.of("medic"), List.of(1));
        // Every point is within the exclusion radius: nothing may spawn.
        run(w, ledger, points(100, 1, new BlockPos(-5, 0, -1), "medic"), Map.of(TYPE, t), 400);
        h.assertTrue(ledger.count(TYPE) == 0, "no loot spawns inside the player exclusion radius");
        // Move the player away: now it may.
        w.player = new BlockPos(10_000, 0, 10_000);
        run(w, ledger, points(100, 1, new BlockPos(-5, 0, -1), "medic"), Map.of(TYPE, t), 400);
        h.assertTrue(ledger.count(TYPE) == 10, "with the player gone, loot spawns");
        h.succeed();
    }

    private static void lifetime(GameTestHelper h) {
        FakeWorld w = new FakeWorld();
        w.time = 100_000;
        LootLedger ledger = new LootLedger();
        SpawnPoints p = points(50, 3, BlockPos.ZERO, "medic");
        LootType t = type(5, 0, 60, 1_000_000, List.of("medic"), List.of(1));
        Map<Identifier, LootType> types = Map.of(TYPE, t);
        ledger.setLastRestockForTest(TYPE, Long.MIN_VALUE / 2);
        run(w, ledger, p, types, 40);
        int spawned = ledger.count(TYPE);
        h.assertTrue(spawned > 0, "something spawned");
        // Freeze restocking, then let the lifetime run out.
        Map<Identifier, LootType> frozen = Map.of(TYPE, type(5, 0, 60, 1_000_000, List.of("nowhere"), List.of(1)));
        run(w, ledger, p, frozen, 60 * 20 + 100);
        h.assertTrue(ledger.count(TYPE) == 0 && w.discarded >= spawned, "untouched loot despawns after its lifetime");
        h.succeed();
    }

    private static void tiersAndUsage(GameTestHelper h) {
        FakeWorld w = new FakeWorld();
        w.time = 100_000;
        w.tier = 1;
        LootLedger ledger = new LootLedger();
        LootType military = type(5, 5, 3600, 0, List.of("military"), List.of(3, 4));
        Map<Identifier, LootType> types = Map.of(TYPE, military);
        run(w, ledger, points(100, 3, BlockPos.ZERO, "military"), types, 200);
        h.assertTrue(ledger.count(TYPE) == 0, "tier-3 loot never spawns in a tier-1 area");
        run(w, ledger, points(100, 3, BlockPos.ZERO, "town"), types, 200);
        h.assertTrue(ledger.count(TYPE) == 0, "military loot never spawns at town points");
        w.tier = 3;
        run(w, ledger, points(100, 3, BlockPos.ZERO, "military"), types, 200);
        h.assertTrue(ledger.count(TYPE) == 5, "military loot spawns at military points in a tier-3 area");
        h.succeed();
    }

    private static void performance(GameTestHelper h) {
        var level = h.getLevel();
        ScarcityEvents.LevelWorld real = new ScarcityEvents.LevelWorld(level);
        FakeWorld fake = new FakeWorld();
        // Real tier/load/player checks, fake entities (so the test doesn't flood the test world).
        ScarcityEngine.LootWorld world = new ScarcityEngine.LootWorld() {
            @Override public long gameTime() { return fake.time; }
            @Override public RandomSource random() { return fake.random; }
            @Override public boolean isLoaded(BlockPos pos) { return real.isLoaded(pos); }
            @Override public boolean nearPlayer(BlockPos pos, int radius) { return real.nearPlayer(pos, radius); }
            @Override public int tier(BlockPos pos) { return real.tier(pos); }
            @Override public UUID spawn(BlockPos pos, ItemStack s, Identifier t, long e) { return fake.spawn(pos, s, t, e); }
            @Override public boolean exists(UUID id, BlockPos pos) { return fake.exists(id, pos); }
            @Override public void discard(UUID id, BlockPos pos) { fake.discard(id, pos); }
        };
        BlockPos origin = h.absolutePos(BlockPos.ZERO);
        SpawnPoints p = new SpawnPoints();
        String[] usages = {"town", "medic", "industrial", "farm", "hunting", "police", "military"};
        for (int i = 0; i < 2000; i++) {
            p.add(origin.offset((i % 45) - 22, 1, (i / 45) - 22), List.of(usages[i % usages.length]));
        }
        Map<Identifier, LootType> types = new LinkedHashMap<>();
        for (int i = 0; i < 60; i++) {
            types.put(WastelineMod.id("perf/" + i), type(30, 10, 120, 5, List.of(usages[i % usages.length]), List.of(1, 2, 3, 4)));
        }
        LootLedger ledger = new LootLedger();
        fake.time = level.getGameTime() + 1_000_000;
        ScarcityEngine.Budget budget = ScarcityEvents.budgetFromConfig();
        // Warm up, then measure.
        for (int i = 0; i < 200; i++) {
            fake.time++;
            ScarcityEngine.tick(world, ledger, p, types, budget);
        }
        int ticks = 1000;
        long start = System.nanoTime();
        for (int i = 0; i < ticks; i++) {
            fake.time++;
            ScarcityEngine.tick(world, ledger, p, types, budget);
        }
        double avgMs = (System.nanoTime() - start) / 1e6 / ticks;
        WastelineMod.LOGGER.info("Scarcity Engine: {} ms average per tick with 2,000 points, 60 types, {} items tracked",
                String.format("%.4f", avgMs), ledger.total());
        h.assertTrue(avgMs < 2.0, "average engine tick " + avgMs + " ms must be under 2 ms");
        h.assertTrue(ledger.total() > 0, "the engine did spawn loot during the test");
        h.succeed();
    }

    private static void discovery(GameTestHelper h) {
        BlockPos stand = h.absolutePos(new BlockPos(1, 1, 1));
        h.getLevel().setBlockAndUpdate(stand, Blocks.BREWING_STAND.defaultBlockState());
        var found = com.wasteline.scarcity.ScarcityEventsAccess.findMarkers(h.getLevel().getChunk(stand));
        h.assertTrue(found.stream().anyMatch(f -> f.pos().equals(stand.above()) && f.usage().contains("medic")),
                "a brewing stand marks a medic spawn point above it");
        h.succeed();
    }

    private static void noStarvation(GameTestHelper h) {
        FakeWorld w = new FakeWorld();
        w.time = 100_000;
        LootLedger ledger = new LootLedger();
        Map<Identifier, LootType> types = new LinkedHashMap<>();
        // First type can never be placed (its usage has no points); the second must still fill up.
        types.put(WastelineMod.id("test/stuck"), type(50, 50, 3600, 0, List.of("nowhere", "town"), List.of(9)));
        types.put(TYPE, type(10, 10, 3600, 0, List.of("medic"), List.of(1)));
        SpawnPoints p = points(60, 3, BlockPos.ZERO, "medic");
        p.add(new BlockPos(500, 0, 500), List.of("town"));
        run(w, ledger, p, types, 400);
        h.assertTrue(ledger.count(TYPE) == 10, "a type that cannot spawn must not starve the others: " + ledger.count(TYPE));
        h.succeed();
    }

    private static void dataLoads(GameTestHelper h) {
        h.assertTrue(ScarcityData.lootTypes().size() >= 40, "the default loot types load: " + ScarcityData.lootTypes().size());
        h.assertTrue(ScarcityData.lootTypes().values().stream().anyMatch(t -> t.item().typeHolder().value() == WastelineItems.RAG.get()),
                "rags are in the loot economy");
        h.assertFalse(ScarcityData.starterKits().isEmpty(), "a starter kit loads");
        h.succeed();
    }
}
