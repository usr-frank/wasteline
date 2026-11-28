package com.wasteline.gametest;

import java.util.Map;

import com.wasteline.climate.ClimateEvents;
import com.wasteline.climate.ClimateParams;
import com.wasteline.climate.ClimateRules;
import com.wasteline.climate.ClimateState;
import com.wasteline.config.WastelineConfig;
import com.wasteline.food.FoodDecay;
import com.wasteline.food.FoodEvents;
import com.wasteline.food.FoodState;
import com.wasteline.gear.GearEvents;
import com.wasteline.gear.ItemCondition;
import com.wasteline.gear.Wardrobe;
import com.wasteline.gear.Wetness;
import com.wasteline.medical.MedicalEvents;
import com.wasteline.medical.MedicalRules;
import com.wasteline.medical.MedicalState;
import com.wasteline.registry.WastelineDataMaps;
import com.wasteline.registry.WastelineItems;

import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import top.theillusivec4.curios.api.CuriosApi;

/** Phase 3 GameTests: clothing, wetness, body heat, food decay, repair and water safety. */
final class ClimateGameTests {
    private ClimateGameTests() {
    }

    static void registerAll() {
        WastelineGameTests.test("soaked_jacket_gives_ten_percent", ClimateGameTests::soakedJacket);
        WastelineGameTests.test("condition_and_wetness_multipliers", ClimateGameTests::multipliers);
        WastelineGameTests.test("naked_in_night_rain_catches_cold", ClimateGameTests::nakedNightRainCold);
        WastelineGameTests.test("clothing_keeps_you_warm", ClimateGameTests::clothingKeepsWarm);
        WastelineGameTests.test("fire_warms_and_dries", ClimateGameTests::fireWarmsAndDries);
        WastelineGameTests.test("raincoat_keeps_rain_out", ClimateGameTests::raincoat);
        WastelineGameTests.test("raw_meat_rots_on_schedule", ClimateGameTests::rawMeatRots);
        WastelineGameTests.test("dried_meat_lasts_longer", ClimateGameTests::driedLastsLonger);
        WastelineGameTests.test("carried_food_ages_faster", ClimateGameTests::carriedFoodAgesFaster);
        WastelineGameTests.test("repair_kits_fix_the_right_things", ClimateGameTests::repairKits);
        WastelineGameTests.test("boiling_makes_water_safe", ClimateGameTests::boilingMakesWaterSafe);
        WastelineGameTests.test("clothing_slots_exist", ClimateGameTests::clothingSlots);
        WastelineGameTests.test("backpacks_have_cargo", ClimateGameTests::backpackCargo);
    }

    private static ClimateParams cp() {
        return ClimateEvents.params();
    }

    private static float clothing(ItemStack stack) {
        return Wardrobe.insulationOf(stack, stack.typeHolder().getData(WastelineDataMaps.CLOTHING));
    }

    private static boolean near(float a, float b) {
        return Math.abs(a - b) < 1e-4f;
    }

    // -------------------------------------------------------------- clothing

    private static void soakedJacket(GameTestHelper h) {
        ItemStack jacket = new ItemStack(WastelineItems.FIELD_JACKET.get());
        float dry = clothing(jacket);
        h.assertTrue(dry > 0f, "a field jacket gives insulation");
        Wetness.set(jacket, Wetness.SOAKED.min + 0.01f);
        h.assertTrue(near(clothing(jacket), dry * 0.10f), "a soaked jacket gives 10% of its insulation, got "
                + clothing(jacket) / dry);
        h.succeed();
    }

    private static void multipliers(GameTestHelper h) {
        ItemStack jacket = new ItemStack(WastelineItems.FIELD_JACKET.get());
        float base = clothing(jacket);
        for (var e : Map.of(100, 1.0f, 60, 0.9f, 40, 0.8f, 10, 0.5f, 0, 0.0f).entrySet()) {
            ItemCondition.set(jacket, e.getKey());
            h.assertTrue(near(clothing(jacket), base * e.getValue()), "condition " + e.getKey() + " keeps " + e.getValue());
        }
        ItemCondition.set(jacket, 100);
        for (var e : Map.of(0.1f, 0.9f, 0.3f, 0.5f, 0.6f, 0.1f, 0.9f, -0.15f).entrySet()) {
            Wetness.set(jacket, e.getKey());
            h.assertTrue(near(clothing(jacket), base * e.getValue()), "wetness " + e.getKey() + " keeps " + e.getValue());
        }
        h.succeed();
    }

    // -------------------------------------------------------------- body heat

    private static ClimateRules.Environment nightRainPlains() {
        return new ClimateRules.Environment(0.8f, 0f, true, true, false, 0f, false);
    }

    private static void nakedNightRainCold(GameTestHelper h) {
        ClimateState s = new ClimateState();
        for (int sec = 0; sec < 600; sec++) {
            ClimateRules.tickSecond(s, nightRainPlains(), 0f, 1f, cp());
        }
        h.assertTrue(s.skinWetness() > 0.5f, "rain soaks a naked survivor");
        h.assertTrue(ClimateRules.feeling(s.heat(), cp()).ordinal() <= ClimateRules.Feeling.COLD.ordinal(),
                "a naked survivor in night rain gets cold (heat " + s.heat() + ")");
        double chance = ClimateRules.coldChancePerMinute(s, cp());
        h.assertTrue(chance > 0, "being cold gives a chance of catching a cold");
        MedicalState m = new MedicalState();
        RandomSource random = RandomSource.create(7);
        for (int t = 0; t < 20 * 60 * 120 && !m.has(MedicalRules.COLD); t++) {
            MedicalRules.tick(m, MedicalEvents.params(), id -> MedicalEvents.disease(h.getLevel().getServer(), id),
                    random, t % 20 == 0, chance);
        }
        h.assertTrue(m.has(MedicalRules.COLD), "a naked survivor in night rain catches a cold");
        h.succeed();
    }

    private static void clothingKeepsWarm(GameTestHelper h) {
        float air = ClimateRules.airTemp(new ClimateRules.Environment(0.8f, 0f, true, false, false, 0f, false), cp());
        float insulation = clothing(new ItemStack(WastelineItems.FIELD_JACKET.get()))
                + clothing(new ItemStack(WastelineItems.CARGO_PANTS.get()))
                + clothing(new ItemStack(WastelineItems.WOOL_BEANIE.get()))
                + clothing(new ItemStack(WastelineItems.HIKING_BOOTS.get()));
        h.assertTrue(ClimateRules.targetHeat(ClimateRules.feltTemp(air, insulation, 0f, cp()), cp())
                > ClimateRules.targetHeat(ClimateRules.feltTemp(air, 0f, 0f, cp()), cp()), "clothes keep you warmer");
        h.succeed();
    }

    private static void fireWarmsAndDries(GameTestHelper h) {
        var cold = nightRainPlains();
        var byFire = new ClimateRules.Environment(0.8f, 0f, true, false, true, 1f, false);
        h.assertTrue(ClimateRules.airTemp(byFire, cp()) > ClimateRules.airTemp(cold, cp()) + cp().fireHeat() * 0.9f,
                "a fire warms you");
        float wet = 0.8f;
        float next = ClimateRules.clothingWetness(wet, 0f, byFire, cp());
        float slow = ClimateRules.clothingWetness(wet, 0f, new ClimateRules.Environment(0.8f, 0f, false, false, true, 0f, false), cp());
        h.assertTrue(next < slow && slow < wet, "clothes dry, faster by a fire");
        h.succeed();
    }

    private static void raincoat(GameTestHelper h) {
        var rain = nightRainPlains();
        float coat = ClimateRules.clothingWetness(0f, WastelineItems.RAINCOAT.get().getDefaultInstance().typeHolder()
                .getData(WastelineDataMaps.CLOTHING).waterproof(), rain, cp());
        float hoodie = ClimateRules.clothingWetness(0f, 0f, rain, cp());
        h.assertTrue(coat < hoodie * 0.2f, "a raincoat gets wet far slower than a hoodie");
        h.succeed();
    }

    // -------------------------------------------------------------- food

    private static void rawMeatRots(GameTestHelper h) {
        ItemStack beef = new ItemStack(Items.BEEF);
        var p = FoodDecay.perishable(beef);
        h.assertTrue(p != null && p.kind() == FoodState.Kind.RAW, "raw beef is perishable raw food");
        long t0 = 1200 * 10;
        FoodDecay.update(beef, t0, 0, 4.0);
        long shelf = FoodDecay.shelfTicks(p, FoodState.Kind.RAW, 4.0);
        FoodDecay.update(beef, t0 + shelf - 1, 0, 4.0);
        h.assertFalse(FoodDecay.isRotten(beef), "raw meat is still good just before its shelf life");
        FoodDecay.update(beef, t0 + shelf, 0, 4.0);
        h.assertTrue(FoodDecay.isRotten(beef), "raw meat rots at its shelf life");
        h.succeed();
    }

    private static void driedLastsLonger(GameTestHelper h) {
        double mult = WastelineConfig.DRIED_SHELF_MULTIPLIER.get();
        ItemStack cooked = new ItemStack(Items.COOKED_BEEF);
        ItemStack dried = new ItemStack(Items.COOKED_BEEF);
        long t0 = 1200 * 10;
        FoodDecay.update(cooked, t0, 0, mult);
        dried.set(WastelineItems.FOOD_STATE.get(), FoodState.made(FoodState.Kind.DRIED, t0));
        long cookedShelf = FoodDecay.shelfTicks(FoodDecay.perishable(cooked), FoodState.Kind.COOKED, mult);
        FoodDecay.update(cooked, t0 + cookedShelf, 0, mult);
        FoodDecay.update(dried, t0 + cookedShelf, 0, mult);
        h.assertTrue(FoodDecay.isRotten(cooked) && !FoodDecay.isRotten(dried), "dried meat outlasts cooked meat");
        h.succeed();
    }

    private static void carriedFoodAgesFaster(GameTestHelper h) {
        ItemStack stored = new ItemStack(Items.BEEF);
        ItemStack carried = new ItemStack(Items.BEEF);
        long t0 = 1200 * 10;
        FoodDecay.update(stored, t0, 0, 4.0);
        FoodDecay.update(carried, t0, 0, 4.0);
        long shelf = FoodDecay.shelfTicks(FoodDecay.perishable(stored), FoodState.Kind.RAW, 4.0);
        long extraPerScan = Math.round(FoodEvents.SCAN_TICKS * (WastelineConfig.INVENTORY_DECAY_MULTIPLIER.get() - 1.0));
        long t = t0;
        while (t < t0 + shelf * 9 / 10) {
            t += FoodEvents.SCAN_TICKS;
            FoodDecay.update(carried, t, extraPerScan, 4.0);
            FoodDecay.update(stored, t, 0, 4.0);
        }
        h.assertTrue(FoodDecay.isRotten(carried) && !FoodDecay.isRotten(stored),
                "food carried in the inventory rots before food in storage");
        h.succeed();
    }

    // -------------------------------------------------------------- repair and water

    private static void repairKits(GameTestHelper h) {
        var sewing = WastelineItems.SEWING_KIT.get().getDefaultInstance().typeHolder().getData(WastelineDataMaps.REPAIR_KIT);
        var whet = WastelineItems.WHETSTONE.get().getDefaultInstance().typeHolder().getData(WastelineDataMaps.REPAIR_KIT);
        var tape = WastelineItems.DUCT_TAPE.get().getDefaultInstance().typeHolder().getData(WastelineDataMaps.REPAIR_KIT);
        ItemStack jacket = new ItemStack(WastelineItems.FIELD_JACKET.get());
        ItemCondition.set(jacket, 20);
        h.assertTrue(GearEvents.repair(sewing, jacket) && ItemCondition.of(jacket) == 20 + sewing.amount(), "a sewing kit mends clothing");
        while (GearEvents.repair(sewing, jacket)) {
        }
        h.assertTrue(ItemCondition.of(jacket) == sewing.cap(), "a sewing kit only mends up to its cap");
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        ItemCondition.set(sword, 30);
        h.assertFalse(GearEvents.repair(sewing, sword), "a sewing kit can't fix a sword");
        h.assertTrue(GearEvents.repair(whet, sword) && ItemCondition.of(sword) > 30, "a whetstone sharpens a sword");
        h.assertFalse(GearEvents.repair(whet, jacket), "a whetstone can't fix a jacket");
        ItemStack pick = new ItemStack(Items.IRON_PICKAXE);
        ItemCondition.set(pick, 10);
        h.assertTrue(GearEvents.repair(tape, pick), "duct tape fixes anything a little");
        h.succeed();
    }

    private static void boilingMakesWaterSafe(GameTestHelper h) {
        ItemStack water = PotionContents.createItemStack(Items.POTION, Potions.WATER);
        h.assertTrue(FoodEvents.isUnsafeWater(water), "a fresh water bottle is untreated");
        for (var type : java.util.List.of(RecipeType.SMELTING, RecipeType.SMOKING, RecipeType.CAMPFIRE_COOKING)) {
            var recipe = h.getLevel().recipeAccess().getRecipeFor(type, new SingleRecipeInput(water), h.getLevel());
            h.assertTrue(recipe.isPresent(), "water can be boiled with " + type);
            ItemStack out = recipe.get().value().assemble(new SingleRecipeInput(water));
            h.assertTrue(FoodEvents.isWaterBottle(out) && !FoodEvents.isUnsafeWater(out), "boiled water is safe (" + type + ")");
        }
        h.assertTrue(water.get(DataComponents.POTION_CONTENTS) != null, "input untouched");
        h.succeed();
    }

    private static void clothingSlots(GameTestHelper h) {
        var slots = CuriosApi.getPlayerSlots(h.getLevel());
        for (String s : java.util.List.of("hands", "body", "belt", "back", "eyes", "face")) {
            h.assertTrue(slots.containsKey(s), "players have a Curios '" + s + "' slot");
        }
        h.succeed();
    }

    private static void backpackCargo(GameTestHelper h) {
        h.assertTrue(com.wasteline.gear.Backpacks.cargo(new ItemStack(WastelineItems.HUNTING_BACKPACK.get())) == 36,
                "a hunting backpack holds 36 items");
        h.assertTrue(com.wasteline.gear.Backpacks.cargo(new ItemStack(WastelineItems.FIELD_JACKET.get())) == 0,
                "a jacket is not a backpack");
        h.succeed();
    }
}
