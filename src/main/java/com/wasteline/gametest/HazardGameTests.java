package com.wasteline.gametest;

import java.util.List;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import com.wasteline.body.BodyEvents;
import com.wasteline.body.BodyRules;
import com.wasteline.body.BodyState;
import com.wasteline.hazard.DynamicEvents;
import com.wasteline.hazard.GasRules;
import com.wasteline.hazard.HazardEvents;
import com.wasteline.registry.WastelineAttachments;
import com.wasteline.registry.WastelineItems;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

/** Phase 8 GameTests: gas, the protective kit and filters, and dynamic events. */
final class HazardGameTests {
    private HazardGameTests() {
    }

    static void registerAll() {
        WastelineGameTests.test("unprotected_survivor_loses_blood_in_gas", HazardGameTests::unprotectedLosesBlood);
        WastelineGameTests.test("full_kit_protects_until_filter_ruined", HazardGameTests::kitProtectsUntilFilterRuined);
        WastelineGameTests.test("gas_zone_phases", HazardGameTests::zonePhases);
        WastelineGameTests.test("events_never_spawn_next_to_players", HazardGameTests::eventsAwayFromPlayers);
        WastelineGameTests.test("events_appear_and_despawn", HazardGameTests::eventsAppearAndDespawn);
    }

    private static void unprotectedLosesBlood(GameTestHelper h) {
        FakePlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "test-survivor"));
        try {
            BodyState body = p.getData(WastelineAttachments.BODY);
            BodyRules.initFresh(body, BodyEvents.params());
            float before = body.blood();
            boolean safe = HazardEvents.exposeOneSecond(p);
            h.assertFalse(safe, "a survivor without the kit is not protected");
            h.assertTrue(body.blood() < before, "an unprotected survivor loses blood in gas");
            h.succeed();
        } finally {
            p.discard();
        }
    }

    private static void kitProtectsUntilFilterRuined(GameTestHelper h) {
        ItemStack head = new ItemStack(WastelineItems.NBC_HOOD.get()), chest = new ItemStack(WastelineItems.NBC_JACKET.get()),
                legs = new ItemStack(WastelineItems.NBC_PANTS.get()), feet = new ItemStack(WastelineItems.NBC_BOOTS.get()),
                gloves = new ItemStack(WastelineItems.NBC_GLOVES.get()), mask = new ItemStack(WastelineItems.GAS_MASK.get());
        h.assertFalse(GasRules.protectedBy(head, chest, legs, feet, gloves, mask), "a mask without a filter does not protect");
        mask.set(WastelineItems.FILTER_LIFE.get(), 100f);
        h.assertTrue(GasRules.protectedBy(head, chest, legs, feet, gloves, mask), "the full kit with a filter protects");
        h.assertFalse(GasRules.protectedBy(ItemStack.EMPTY, chest, legs, feet, gloves, mask), "every piece is needed (hood)");
        h.assertFalse(GasRules.protectedBy(head, chest, legs, feet, ItemStack.EMPTY, mask), "every piece is needed (gloves)");
        int seconds = 0;
        while (GasRules.protectedBy(head, chest, legs, feet, gloves, mask) && seconds < 100_000) {
            GasRules.wearFilter(mask, com.wasteline.config.WastelineConfig.FILTER_WEAR.get().floatValue());
            seconds++;
        }
        h.assertTrue(GasRules.filterLife(mask) == 0f, "the filter wears out in gas");
        h.assertFalse(GasRules.protectedBy(head, chest, legs, feet, gloves, mask), "a ruined filter stops protecting");
        h.assertTrue(seconds > 10, "a filter lasts a while (" + seconds + " s)");
        h.succeed();
    }

    private static void zonePhases(GameTestHelper h) {
        GasRules.Zone z = new GasRules.Zone(0, 0, 10, 100, 200);
        h.assertTrue(z.phase(50) == GasRules.Phase.WARNING && z.phase(150) == GasRules.Phase.ACTIVE
                && z.phase(200) == GasRules.Phase.ENDED, "warning, then active, then ended");
        h.assertFalse(GasRules.inGas(List.of(z), 0, 0, 50), "no gas during the flare warning");
        h.assertTrue(GasRules.inGas(List.of(z), 5, 5, 150), "gas inside the radius while active");
        h.assertFalse(GasRules.inGas(List.of(z), 20, 0, 150), "no gas outside the radius");
        h.succeed();
    }

    private static void eventsAwayFromPlayers(GameTestHelper h) {
        RandomSource r = RandomSource.create(9);
        List<Vec3> players = List.of(new Vec3(0, 64, 0), new Vec3(300, 64, 300), new Vec3(-300, 64, 100));
        for (int i = 0; i < 200; i++) {
            BlockPos spot = DynamicEvents.pickLocation(r, BlockPos.ZERO, 600, players, 96, 16);
            if (spot != null) {
                for (Vec3 p : players) {
                    h.assertTrue(Math.hypot(p.x - spot.getX(), p.z - spot.getZ()) >= 96, "an event spawned next to a player");
                }
            }
        }
        h.assertTrue(DynamicEvents.pickLocation(r, BlockPos.ZERO, 20, List.of(Vec3.ZERO), 96, 16) == null,
                "with nowhere far enough from players, no event spawns");
        h.succeed();
    }

    private static void eventsAppearAndDespawn(GameTestHelper h) {
        DynamicEvents events = new DynamicEvents();
        BlockPos at = h.absolutePos(new BlockPos(1, 0, 1));
        long now = h.getLevel().getGameTime();
        DynamicEvents.Active a = events.start(h.getLevel(), DynamicEvents.Kind.HELI_CRASH, at, now);
        h.assertTrue(!a.blocks().isEmpty(), "the wreck is built");
        h.assertTrue(a.blocks().stream().anyMatch(p -> h.getLevel().getBlockState(p).is(Blocks.CAMPFIRE)), "it smokes");
        long guards = a.entities().stream().map(id -> h.getLevel().getEntity(id))
                .filter(e -> e instanceof com.wasteline.infected.Infected).count();
        h.assertTrue(guards >= 3, "infected guard the crash");
        h.assertTrue(events.cleanup(h.getLevel(), now + 10) == 0, "it stays until its lifetime ends");
        h.assertTrue(events.cleanup(h.getLevel(), a.expiresAt()) == 1, "it despawns after its lifetime");
        h.assertTrue(a.blocks().stream().allMatch(p -> h.getLevel().getBlockState(p).isAir()), "its blocks are gone");
        h.assertTrue(a.entities().stream().map(id -> h.getLevel().getEntity(id)).allMatch(e -> e == null || e.isRemoved()),
                "its guards and loot are gone");
        h.succeed();
    }

    static boolean gone(Entity e) {
        return e == null || e.isRemoved();
    }
}
