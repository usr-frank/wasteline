package com.wasteline.gametest;

import java.util.UUID;

import com.mojang.authlib.GameProfile;
import com.wasteline.body.BodyEvents;
import com.wasteline.body.BodyRules;
import com.wasteline.body.BodyState;
import com.wasteline.body.FoodRules;
import com.wasteline.climate.ClimateEvents;
import com.wasteline.config.WastelineConfig;
import com.wasteline.food.FoodDecay;
import com.wasteline.food.FoodEvents;
import com.wasteline.gear.QuickWear;
import com.wasteline.infected.Infected;
import com.wasteline.infected.InfectedKind;
import com.wasteline.infected.InfectedLoot;
import com.wasteline.registry.WastelineAttachments;
import com.wasteline.registry.WastelineEntities;
import com.wasteline.registry.WastelineItems;
import com.wasteline.scarcity.ScarcityEngine;
import com.wasteline.vehicle.Car;
import com.wasteline.vehicle.CarRules;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayer;
import top.theillusivec4.curios.api.CuriosApi;

/** GameTests for the second playtest's feedback: wearing, car parts, water, warmth, bodies and loot. */
final class PlaytestFixGameTests {
    private PlaytestFixGameTests() {
    }

    static void registerAll() {
        WastelineGameTests.test("right_click_wears_gloves", PlaytestFixGameTests::wearGloves);
        WastelineGameTests.test("right_click_fits_car_parts", PlaytestFixGameTests::fitCarParts);
        WastelineGameTests.test("drink_from_water_bucket", PlaytestFixGameTests::drinkBucket);
        WastelineGameTests.test("all_food_gives_some_water", PlaytestFixGameTests::foodWater);
        WastelineGameTests.test("torches_warm_a_little", PlaytestFixGameTests::torchWarmth);
        WastelineGameTests.test("infected_bodies_stay", PlaytestFixGameTests::bodiesStay);
        WastelineGameTests.test("infected_loot_fits_kind_and_loot_scales", PlaytestFixGameTests::lootFits);
    }

    private static FakePlayer survivor(GameTestHelper h) {
        FakePlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "test-survivor"));
        p.setInvulnerable(false);
        BodyRules.initFresh(p.getData(WastelineAttachments.BODY), BodyEvents.params());
        return p;
    }

    private static void wearGloves(GameTestHelper h) {
        FakePlayer p = survivor(h);
        try {
            ItemStack gloves = new ItemStack(WastelineItems.WOOL_GLOVES.get());
            h.assertTrue("hands".equals(QuickWear.slotFor(gloves)), "gloves go in the hands slot");
            h.assertTrue(QuickWear.slotFor(new ItemStack(WastelineItems.RAG.get())) == null, "a rag is not clothing");
            p.setItemInHand(InteractionHand.MAIN_HAND, gloves);
            boolean hasCurios = CuriosApi.getCuriosInventory(p).map(c -> !c.getCurios().isEmpty()).orElse(false);
            boolean wore = QuickWear.wear(p, p.getMainHandItem(), "hands");
            if (hasCurios) {
                h.assertTrue(wore && p.getMainHandItem().isEmpty(), "right-click puts the gloves on (slots: "
                        + CuriosApi.getCuriosInventory(p).map(c -> c.getCurios().keySet().toString()).orElse("none") + ")");
                h.assertTrue(CuriosApi.getCuriosInventory(p).map(c -> c.isEquipped(WastelineItems.WOOL_GLOVES.get())).orElse(false),
                        "the gloves are in the Curios hands slot");
            } else {
                // NeoForge's FakePlayer gets no Curios slots (they are added when a player joins): wearing must fail safely.
                h.assertTrue(!wore && p.getMainHandItem().getCount() == 1, "without a Curios inventory nothing is lost");
            }
            h.succeed();
        } finally {
            p.discard();
        }
    }

    private static void fitCarParts(GameTestHelper h) {
        Car car = h.spawn(WastelineEntities.CAR.get(), new BlockPos(1, 1, 1));
        FakePlayer p = survivor(h);
        try {
            ItemStack wheels = new ItemStack(WastelineItems.CAR_WHEEL.get(), 4);
            ItemStack spare = new ItemStack(WastelineItems.CAR_WHEEL.get(), 2);
            car.install(p, wheels);
            h.assertTrue(wheels.isEmpty() && car.parts().countItem(WastelineItems.CAR_WHEEL.get()) == 4, "four wheels fitted");
            car.install(p, spare);
            h.assertTrue(spare.getCount() == 2, "a fifth wheel doesn't fit");
            ItemStack battery = new ItemStack(WastelineItems.CAR_BATTERY.get());
            car.install(p, battery);
            h.assertTrue(battery.isEmpty(), "the battery is fitted");
            var missing = CarRules.missing(CarRules.Parts.of(car.contents()), car.fuel());
            h.assertTrue(missing.contains("item.wasteline.spark_plug") && missing.contains("item.wasteline.radiator")
                    && missing.contains("hud.wasteline.fuel") && !missing.contains("item.wasteline.car_wheel"),
                    "the car says it still needs a spark plug, a radiator and fuel");
            h.assertTrue(CarRules.isPart(spare) && !CarRules.isPart(new ItemStack(Items.STICK)), "parts are recognised");
            h.succeed();
        } finally {
            p.discard();
            car.discard();
        }
    }

    private static void drinkBucket(GameTestHelper h) {
        FakePlayer p = survivor(h);
        try {
            BodyState body = p.getData(WastelineAttachments.BODY);
            body.setStomach(0f);
            float before = body.water();
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
            FoodEvents.drinkBucket(p, InteractionHand.MAIN_HAND);
            float gained = body.water() - before;
            float expected = Math.min(WastelineConfig.BUCKET_DRINK_WATER.get().floatValue(), BodyEvents.params().maxWater() - before);
            h.assertTrue(Math.abs(gained - expected) < 1f, "drinking a bucket gives its water (" + gained + ")");
            h.assertTrue(p.getMainHandItem().is(Items.BUCKET), "an empty bucket is left");
            h.succeed();
        } finally {
            p.discard();
        }
    }

    private static void foodWater(GameTestHelper h) {
        var beef = FoodRules.nutritionOf(new ItemStack(Items.COOKED_BEEF));
        var bread = FoodRules.nutritionOf(new ItemStack(Items.BREAD));
        var apple = FoodRules.nutritionOf(new ItemStack(Items.APPLE));
        h.assertTrue(beef != null && beef.water() > 0f && bread != null && bread.water() > 0f, "every food gives some water");
        h.assertTrue(apple != null && apple.water() >= 200f, "fruit is juicy");
        var raw = FoodDecay.perishable(new ItemStack(Items.BEEF));
        var cooked = FoodDecay.perishable(new ItemStack(Items.COOKED_BEEF));
        h.assertTrue(raw != null && cooked != null && cooked.shelfLifeSeconds() >= raw.shelfLifeSeconds() * 5,
                "cooked meat keeps far longer than raw meat");
        h.succeed();
    }

    private static void torchWarmth(GameTestHelper h) {
        BlockPos here = h.absolutePos(new BlockPos(1, 1, 1));
        int r = WastelineConfig.FIRE_RADIUS.get();
        h.assertTrue(ClimateEvents.fireNearness(h.getLevel(), here, r) == 0f, "nothing warm nearby yet");
        h.setBlock(new BlockPos(2, 1, 1), Blocks.TORCH);
        float torch = ClimateEvents.fireNearness(h.getLevel(), here, r);
        h.setBlock(new BlockPos(2, 1, 1), Blocks.CAMPFIRE);
        float fire = ClimateEvents.fireNearness(h.getLevel(), here, r);
        h.setBlock(new BlockPos(2, 1, 1), Blocks.AIR);
        h.assertTrue(torch > 0f && torch < fire, "a torch warms, less than a lit campfire (" + torch + " vs " + fire + ")");
        h.succeed();
    }

    private static void bodiesStay(GameTestHelper h) {
        Infected infected = h.spawn(WastelineEntities.infected(InfectedKind.CIVILIAN), new BlockPos(1, 1, 1));
        infected.kill(h.getLevel());
        h.runAfterDelay(60, () -> {
            h.assertFalse(infected.isAlive(), "the infected is dead");
            h.assertFalse(infected.isRemoved(), "its body is still there three seconds later");
            infected.discard();
            h.succeed();
        });
    }

    private static void lootFits(GameTestHelper h) {
        h.assertTrue(InfectedLoot.usage(InfectedKind.POLICE).equals("police")
                && InfectedLoot.usage(InfectedKind.SOLDIER).equals("military"), "loot usage follows the kind");
        RandomSource r = RandomSource.create(1);
        for (InfectedKind k : InfectedKind.values()) {
            h.assertFalse(InfectedLoot.roll(k, r).isEmpty(), k + " can carry something");
        }
        ScarcityEngine.Budget b = new ScarcityEngine.Budget(8, 64, 4, 48, 3.0);
        h.assertTrue(b.scaled(5) == 15 && b.scaled(1) == 3, "the loot multiplier scales nominal and min counts");
        h.succeed();
    }
}
