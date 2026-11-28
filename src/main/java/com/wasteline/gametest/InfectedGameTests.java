package com.wasteline.gametest;

import java.util.UUID;

import com.mojang.authlib.GameProfile;
import com.wasteline.config.WastelineConfig;
import com.wasteline.infected.BrownBear;
import com.wasteline.infected.Infected;
import com.wasteline.infected.InfectedEvents;
import com.wasteline.infected.InfectedKind;
import com.wasteline.infected.Senses;
import com.wasteline.registry.WastelineEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

/** Phase 5 GameTests: sight and memory, screamers, noise, and the infected's limits. */
final class InfectedGameTests {
    private InfectedGameTests() {
    }

    static void registerAll() {
        WastelineGameTests.test("crouching_and_breaking_sight_loses_infected", InfectedGameTests::crouchAndLos);
        WastelineGameTests.test("screamer_pulls_infected_in_radius", InfectedGameTests::screamer);
        WastelineGameTests.test("loud_actions_draw_infected", InfectedGameTests::loudActions);
        WastelineGameTests.test("infected_no_doors_ladders_or_sunburn", InfectedGameTests::limits);
        WastelineGameTests.test("infected_types_have_their_stats", InfectedGameTests::stats);
        WastelineGameTests.test("infected_mix_follows_tier", InfectedGameTests::mixByTier);
        WastelineGameTests.test("bears_exist_and_hunt", InfectedGameTests::bear);
    }

    private static Infected spawn(GameTestHelper h, InfectedKind kind, BlockPos rel) {
        Infected i = h.spawn(WastelineEntities.infected(kind), rel);
        i.applyStats();
        return i;
    }

    private static void crouchAndLos(GameTestHelper h) {
        Senses.Sight s = Senses.Sight.fromConfig();
        Vec3 eyes = Vec3.ZERO, look = new Vec3(0, 0, 1);
        Vec3 target = new Vec3(0, 0, s.range() * 0.6); // well inside daylight range
        h.assertTrue(Senses.sees(s, 1.0, eyes, look, target, false, false, true, true), "a standing survivor ahead is seen");
        h.assertFalse(Senses.sees(s, 1.0, eyes, look, target, true, false, true, true), "the same survivor crouching is not");
        h.assertFalse(Senses.sees(s, 1.0, eyes, look, target, false, false, false, true), "a wall (no line of sight) hides them");
        h.assertFalse(Senses.sees(s, 1.0, eyes, look, new Vec3(0, 0, -5), false, false, true, true),
                "a new target behind the infected is outside its sight cone");
        int lose = WastelineConfig.LOSE_TARGET_SECONDS.get() * 20;
        h.assertFalse(Senses.lost(1000, 1000 - lose, lose), "a target just out of sight is still chased");
        h.assertTrue(Senses.lost(1000, 1000 - lose - 1, lose), "a target unseen for long enough is lost");
        h.succeed();
    }

    private static void screamer(GameTestHelper h) {
        Infected screamer = spawn(h, InfectedKind.SCREAMER, new BlockPos(1, 1, 1));
        Infected near = spawn(h, InfectedKind.CIVILIAN, new BlockPos(1, 1, 6));
        FakePlayer survivor = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "test-survivor"));
        survivor.snapTo(h.absolutePos(new BlockPos(1, 1, 3)).getCenter());
        try {
            h.assertTrue(near.interest() == null, "the other infected starts idle");
            screamer.onSpotted(survivor);
            h.assertTrue(near.interest() != null && near.interest().closerThan(survivor.blockPosition(), 1.5),
                    "a screamer's call sends infected within its radius toward the survivor");
            // Outside the radius nobody hears: check the cut-off directly.
            Infected far = spawn(h, InfectedKind.CIVILIAN, new BlockPos(1, 1, 1));
            int heard = Infected.alertNear(h.getLevel(), h.absolutePos(new BlockPos(1, 1, 30)), 5.0);
            h.assertTrue(heard == 0 && far.interest() == null, "infected outside the radius are not called");
            far.discard();
            h.succeed();
        } finally {
            screamer.discard();
            near.discard();
            survivor.discard();
        }
    }

    private static void loudActions(GameTestHelper h) {
        double breakRadius = InfectedEvents.noiseRadius(GameEvent.BLOCK_DESTROY, null);
        h.assertTrue(breakRadius > 0, "breaking a block makes noise (wasteline:noise data map)");
        double explode = InfectedEvents.noiseRadius(GameEvent.EXPLODE, null);
        h.assertTrue(explode > breakRadius, "explosions carry further than breaking a block");
        FakePlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "test-survivor"));
        p.setShiftKeyDown(true);
        h.assertTrue(InfectedEvents.noiseRadius(GameEvent.STEP, p) == 0, "crouched footsteps are silent");
        p.setShiftKeyDown(false);
        double walk = InfectedEvents.noiseRadius(GameEvent.STEP, p);
        p.setSprinting(true);
        h.assertTrue(InfectedEvents.noiseRadius(GameEvent.STEP, p) > walk, "sprinting is louder than walking");
        p.discard();

        // Check the distance cut-off with a short radius so every infected stays in the loaded test area.
        double radius = Math.min(breakRadius, 5.0);
        BlockPos noise = h.absolutePos(new BlockPos(1, 1, 1));
        Infected inRange = spawn(h, InfectedKind.CIVILIAN, new BlockPos(1, 1, 1 + (int) Math.floor(radius) - 2));
        Infected outOfRange = spawn(h, InfectedKind.CIVILIAN, new BlockPos(1, 1, 1 + (int) Math.ceil(radius) + 3));
        try {
            Infected.alertNear(h.getLevel(), noise, radius);
            h.assertTrue(inRange.interest() != null, "an infected within the configured distance comes to the noise");
            h.assertTrue(outOfRange.interest() == null, "an infected beyond it does not");
            h.succeed();
        } finally {
            inRange.discard();
            outOfRange.discard();
        }
    }

    private static void limits(GameTestHelper h) {
        Infected i = spawn(h, InfectedKind.CIVILIAN, new BlockPos(1, 1, 1));
        try {
            h.assertFalse(i.canBreakDoors(), "infected can't break or open doors");
            h.assertFalse(i.onClimbable(), "infected can't climb ladders");
            h.assertFalse(i.isBaby(), "there are no baby infected");
            h.assertFalse(i.isOnFire(), "infected don't burn");
            h.succeed();
        } finally {
            i.discard();
        }
    }

    private static void stats(GameTestHelper h) {
        Infected soldier = spawn(h, InfectedKind.SOLDIER, new BlockPos(1, 1, 1));
        Infected civilian = spawn(h, InfectedKind.CIVILIAN, new BlockPos(1, 1, 1));
        try {
            h.assertTrue(soldier.getAttributeValue(Attributes.MAX_HEALTH) > civilian.getAttributeValue(Attributes.MAX_HEALTH),
                    "soldiers are tougher than civilians");
            h.assertTrue(soldier.getAttributeValue(Attributes.ARMOR) > civilian.getAttributeValue(Attributes.ARMOR),
                    "soldiers wear armor");
            h.assertTrue(soldier.getHealth() == soldier.getMaxHealth(), "infected spawn at full health");
            h.succeed();
        } finally {
            soldier.discard();
            civilian.discard();
        }
    }

    private static void mixByTier(GameTestHelper h) {
        RandomSource r = RandomSource.create(3);
        for (int i = 0; i < 500; i++) {
            InfectedKind k = InfectedEvents.pickKind(1, r);
            h.assertTrue(k != InfectedKind.SOLDIER && k != InfectedKind.ARMORED, "no soldiers or armored infected in tier 1");
        }
        boolean soldierSeen = false;
        for (int i = 0; i < 500 && !soldierSeen; i++) {
            soldierSeen = InfectedEvents.pickKind(4, r) == InfectedKind.SOLDIER;
        }
        h.assertTrue(soldierSeen, "soldiers appear in tier 4");
        h.succeed();
    }

    private static void bear(GameTestHelper h) {
        BrownBear bear = h.spawn(WastelineEntities.BROWN_BEAR.get(), new BlockPos(1, 1, 1));
        try {
            h.assertTrue(bear.getAttributeValue(Attributes.MAX_HEALTH) >= 40, "a brown bear is tough");
            h.assertTrue(bear.targetSelector.getAvailableGoals().stream()
                    .anyMatch(g -> g.getGoal() instanceof net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<?>),
                    "a brown bear hunts");
            h.succeed();
        } finally {
            bear.discard();
        }
    }
}
