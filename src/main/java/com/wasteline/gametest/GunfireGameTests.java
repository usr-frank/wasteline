package com.wasteline.gametest;

import java.util.UUID;

import com.mojang.authlib.GameProfile;
import com.wasteline.compat.tacz.Gunfire;
import com.wasteline.compat.tacz.TaczCompat;
import com.wasteline.config.WastelineConfig;
import com.wasteline.gear.ItemCondition;
import com.wasteline.infected.Infected;
import com.wasteline.infected.InfectedKind;
import com.wasteline.registry.WastelineEntities;
import com.wasteline.scarcity.ScarcityData;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * Phase 6 GameTests. The test server runs without TaCZ, which is itself the first criterion
 * ("the mod runs normally without TaCZ"); the gunshot rules are tested directly.
 */
final class GunfireGameTests {
    private GunfireGameTests() {
    }

    static void registerAll() {
        WastelineGameTests.test("runs_without_tacz", GunfireGameTests::runsWithoutTacz);
        WastelineGameTests.test("gunshots_draw_infected", GunfireGameTests::gunshotsDrawInfected);
        WastelineGameTests.test("worn_guns_jam", GunfireGameTests::wornGunsJam);
        WastelineGameTests.test("guns_wear_with_use", GunfireGameTests::gunsWear);
    }

    private static void runsWithoutTacz(GameTestHelper h) {
        h.assertFalse(TaczCompat.present(), "the test server has no TaCZ");
        h.assertTrue(ScarcityData.lootTypes().keySet().stream().noneMatch(k -> k.getNamespace().equals("tacz")),
                "without TaCZ, no TaCZ loot is loaded (and nothing failed to parse)");
        h.succeed();
    }

    private static void gunshotsDrawInfected(GameTestHelper h) {
        FakePlayer shooter = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "test-shooter"));
        shooter.snapTo(h.absolutePos(new BlockPos(1, 1, 1)).getCenter());
        Infected listener = h.spawn(WastelineEntities.infected(InfectedKind.CIVILIAN), new BlockPos(1, 1, 3)); // stays in the loaded test area
        try {
            h.assertTrue(WastelineConfig.GUNSHOT_NOISE.get() > 20, "gunshots carry far");
            int heard = Gunfire.onShot(h.getLevel(), shooter, new ItemStack(Items.CROSSBOW), RandomSource.create(1));
            h.assertTrue(heard >= 1 && listener.interest() != null, "a gunshot draws infected to the shooter");
            h.succeed();
        } finally {
            listener.discard();
            shooter.discard();
        }
    }

    private static void wornGunsJam(GameTestHelper h) {
        ItemStack gun = new ItemStack(Items.STICK); // any item: condition lives in a component
        ItemCondition.set(gun, 100);
        h.assertTrue(Gunfire.jamChance(gun) == 0.0, "a pristine gun never jams");
        ItemCondition.set(gun, 0);
        h.assertTrue(Gunfire.jamChance(gun) == 1.0, "a ruined gun always jams");
        ItemCondition.set(gun, 40);
        double damaged = Gunfire.jamChance(gun);
        ItemCondition.set(gun, 10);
        h.assertTrue(Gunfire.jamChance(gun) > damaged && damaged > 0, "the worse the condition, the more it jams");
        h.succeed();
    }

    private static void gunsWear(GameTestHelper h) {
        FakePlayer shooter = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "test-shooter"));
        ItemStack gun = new ItemStack(Items.STICK);
        ItemCondition.set(gun, 100);
        RandomSource r = RandomSource.create(5);
        for (int i = 0; i < 2000; i++) {
            Gunfire.onShot(h.getLevel(), shooter, gun, r);
        }
        shooter.discard();
        h.assertTrue(ItemCondition.of(gun) < 100, "firing wears a gun down");
        h.succeed();
    }
}
