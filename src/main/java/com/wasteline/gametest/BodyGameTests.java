package com.wasteline.gametest;

import java.util.UUID;

import com.mojang.authlib.GameProfile;
import com.wasteline.body.BodyEvents;
import com.wasteline.body.BodyParams;
import com.wasteline.body.BodyRules;
import com.wasteline.body.BodyState;
import com.wasteline.body.FoodRules;
import com.wasteline.body.StaminaRules;
import com.wasteline.lifecycle.LogoutBodies;
import com.wasteline.lifecycle.LogoutBodyLedger;
import com.wasteline.registry.WastelineAttachments;
import com.wasteline.registry.WastelineDataMaps.Nutrition;

import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

/**
 * Phase 1 GameTests. Expected values are derived from the live config, so the
 * tests check the rules, not one particular set of numbers.
 */
final class BodyGameTests {
    private static final float EPS = 0.01f;

    private BodyGameTests() {
    }

    static void registerAll() {
        WastelineGameTests.test("energy_water_drain", BodyGameTests::energyWaterDrain);
        WastelineGameTests.test("blood_regenerates_when_fed", BodyGameTests::bloodRegenerates);
        WastelineGameTests.test("health_regen_needs_food_and_water", BodyGameTests::healthRegenNeedsFood);
        WastelineGameTests.test("damage_costs_blood_and_shock", BodyGameTests::damageCostsBloodAndShock);
        WastelineGameTests.test("shock_knockout_and_wake", BodyGameTests::shockKnockoutAndWake);
        WastelineGameTests.test("stamina_weight_penalty", BodyGameTests::staminaWeightPenalty);
        WastelineGameTests.test("sprint_exhausts_stamina", BodyGameTests::sprintExhausts);
        WastelineGameTests.test("overeating_vomits", BodyGameTests::overeatingVomits);
        WastelineGameTests.test("vanilla_food_converted", BodyGameTests::vanillaFoodConverted);
        WastelineGameTests.test("vanilla_hunger_pinned", BodyGameTests::vanillaHungerPinned);
        WastelineGameTests.test("body_state_survives_save", BodyGameTests::bodyStateSurvivesSave);
        WastelineGameTests.test("bleeding_out_kills", BodyGameTests::bleedingOutKills);
        WastelineGameTests.test("starvation_kills_at_zero_health", BodyGameTests::starvationKills);
        WastelineGameTests.test("killing_logout_body_marks_owner", BodyGameTests::killingLogoutBodyMarksOwner);
    }

    // ------------------------------------------------------------- helpers

    private static BodyParams params() {
        return BodyEvents.params();
    }

    private static BodyState fresh(BodyParams p) {
        BodyState s = new BodyState();
        BodyRules.initFresh(s, p);
        return s;
    }

    private static boolean near(float a, float b) {
        return Math.abs(a - b) <= EPS * Math.max(1f, Math.abs(b));
    }

    private static void tick(BodyState s, BodyParams p, int ticks, boolean sprinting, boolean hurt) {
        for (int i = 0; i < ticks; i++) {
            BodyRules.metabolize(s, p, sprinting, hurt);
        }
    }

    /** A real survival-mode player with an already-initialised body (so no coastal teleport). */
    private static ServerPlayer survivor(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(
                new GameProfile(UUID.randomUUID(), "test-survivor"), false);
        // Joins as creative so the first-login coastal teleport ignores it, then becomes a survivor.
        // (Touching attachments before the player has a connection would try to sync and fail.)
        GameType[] mode = {GameType.CREATIVE};
        ServerPlayer player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation()) {
            @Override
            public GameType gameMode() {
                return mode[0];
            }
        };
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.connection.markClientLoaded();
        mode[0] = GameType.SURVIVAL;
        player.setGameMode(GameType.SURVIVAL); // also clears creative abilities (invulnerability)
        BodyRules.initFresh(player.getData(WastelineAttachments.BODY), params());
        return player;
    }

    /** Removes a test player without leaving a logout body behind. */
    private static void remove(ServerPlayer player) {
        if (player.isAlive()) {
            player.setHealth(0f);
        }
        player.level().getServer().getPlayerList().remove(player);
    }

    // --------------------------------------------------------------- tests

    private static void energyWaterDrain(GameTestHelper helper) {
        BodyParams p = params();
        BodyState s = fresh(p);
        s.setEnergy(1000f);
        s.setWater(1000f);
        tick(s, p, 20 * 60, false, false);
        helper.assertTrue(near(s.energy(), 1000f - p.energyDrain() * 60f), "energy after 60 s at rest: " + s.energy());
        helper.assertTrue(near(s.water(), 1000f - p.waterDrain() * 60f), "water after 60 s at rest: " + s.water());

        s.setEnergy(1000f);
        s.setWater(1000f);
        tick(s, p, 20 * 10, true, false);
        float mul = p.sprintDrainMultiplier();
        helper.assertTrue(near(s.energy(), 1000f - p.energyDrain() * mul * 10f), "energy after 10 s sprinting: " + s.energy());
        helper.assertTrue(near(s.water(), 1000f - p.waterDrain() * mul * 10f), "water after 10 s sprinting: " + s.water());
        helper.succeed();
    }

    private static void bloodRegenerates(GameTestHelper helper) {
        BodyParams p = params();
        BodyState s = fresh(p);
        s.setEnergy(p.maxEnergy());
        s.setWater(p.maxWater());
        s.setBlood(p.bloodDeathThreshold() + 100f);
        float before = s.blood();
        tick(s, p, 20 * 10, false, false);
        helper.assertTrue(near(s.blood(), Math.min(p.maxBlood(), before + p.bloodRegen() * 10f)),
                "blood after 10 s well fed: " + s.blood());

        s.setEnergy(0f);
        s.setWater(0f);
        before = s.blood();
        tick(s, p, 20 * 10, false, false);
        helper.assertTrue(s.blood() <= before, "blood must not regenerate while starving");
        helper.succeed();
    }

    private static void healthRegenNeedsFood(GameTestHelper helper) {
        BodyParams p = params();
        BodyState s = fresh(p);
        s.setEnergy(p.maxEnergy());
        s.setWater(p.maxWater());
        BodyRules.Outcome fed = BodyRules.metabolize(s, p, false, true);
        helper.assertTrue(near(fed.heal(), p.healthRegen() * BodyRules.TICK_SECONDS), "well fed survivor should heal");

        s.setEnergy(p.healthRegenMinStat() - 10f);
        BodyRules.Outcome hungry = BodyRules.metabolize(s, p, false, true);
        helper.assertTrue(hungry.heal() == 0f, "hungry survivor must not heal");
        helper.succeed();
    }

    private static void damageCostsBloodAndShock(GameTestHelper helper) {
        BodyParams p = params();
        BodyState s = fresh(p);
        BodyRules.applyDamage(s, p, 2f);
        helper.assertTrue(near(s.blood(), p.maxBlood() - 2f * p.bloodPerDamage()), "blood after 2 damage: " + s.blood());
        helper.assertTrue(near(s.shock(), Math.min(100f, 2f * p.shockPerDamage())), "shock after 2 damage: " + s.shock());
        helper.succeed();
    }

    private static void shockKnockoutAndWake(GameTestHelper helper) {
        BodyParams p = params();
        BodyState s = fresh(p);
        boolean out = BodyRules.applyDamage(s, p, 100f / Math.max(0.01f, p.shockPerDamage()) + 1f);
        helper.assertTrue(out && s.isUnconscious(), "enough shock must knock the survivor out");

        int ticks = 0;
        while (s.isUnconscious() && ticks <= p.unconsciousMaxTicks() + 1) {
            BodyRules.metabolize(s, p, false, false);
            ticks++;
        }
        helper.assertFalse(s.isUnconscious(), "survivor must wake up by the maximum time");
        helper.assertTrue(ticks >= Math.min(p.unconsciousMinTicks(), p.unconsciousMaxTicks()),
                "woke too early: " + ticks + " ticks");
        helper.succeed();
    }

    private static void staminaWeightPenalty(GameTestHelper helper) {
        BodyParams p = params();
        helper.assertTrue(near(StaminaRules.maxStaminaFor(p.freeCarryKg(), p), p.maxStamina()),
                "no penalty at the free allowance");
        float kg = p.freeCarryKg() + 4f;
        helper.assertTrue(near(StaminaRules.maxStaminaFor(kg, p), p.maxStamina() - 4f * p.penaltyPerKg()),
                "penalty per kg above the allowance");
        helper.assertTrue(near(StaminaRules.maxStaminaFor(10_000f, p), p.minMaxStamina()),
                "max stamina never drops below the floor");
        helper.succeed();
    }

    private static void sprintExhausts(GameTestHelper helper) {
        BodyParams p = params();
        BodyState s = fresh(p);
        int ticks = 0;
        while (!s.isExhausted() && ticks < 20 * 600) {
            StaminaRules.applyTick(s, p, true);
            ticks++;
        }
        helper.assertTrue(s.isExhausted(), "sprinting must eventually exhaust stamina");
        float expectedSeconds = p.maxStamina() / p.sprintCost();
        helper.assertTrue(Math.abs(ticks / 20f - expectedSeconds) <= 0.2f, "exhausted after " + ticks / 20f + " s");
        while (s.isExhausted() && ticks < 20 * 1200) {
            StaminaRules.applyTick(s, p, false);
            ticks++;
        }
        helper.assertFalse(s.isExhausted(), "resting must restore the ability to sprint");
        helper.succeed();
    }

    private static void overeatingVomits(GameTestHelper helper) {
        BodyParams p = params();
        BodyState s = fresh(p);
        s.setEnergy(2000f);
        s.setWater(2000f);
        boolean vomited = FoodRules.consume(s, p, new Nutrition(100f, 100f, p.stomachCapacity() * 0.5f));
        helper.assertFalse(vomited, "half a stomach must not cause vomiting");
        vomited = FoodRules.consume(s, p, new Nutrition(100f, 100f, p.stomachCapacity() * 0.6f));
        helper.assertTrue(vomited, "overfilling the stomach must cause vomiting");
        helper.assertTrue(s.stomach() == 0f, "vomiting empties the stomach");
        helper.assertTrue(near(s.energy(), 2200f - p.vomitEnergyLoss()), "energy after vomiting: " + s.energy());
        helper.succeed();
    }

    private static void vanillaFoodConverted(GameTestHelper helper) {
        Nutrition potion = FoodRules.nutritionOf(new ItemStack(Items.POTION));
        helper.assertTrue(potion != null && potion.water() > 0f, "a potion (water bottle) must give water via the data map");
        ItemStack bread = new ItemStack(Items.BREAD);
        Nutrition breadN = FoodRules.nutritionOf(bread);
        int nutrition = bread.get(DataComponents.FOOD).nutrition();
        helper.assertTrue(breadN != null && breadN.energy() > 0f && breadN.energy() >= nutrition,
                "unlisted food falls back to its vanilla nutrition");
        helper.assertTrue(FoodRules.nutritionOf(new ItemStack(Items.STONE)) == null, "stone is not food");
        helper.succeed();
    }

    private static void vanillaHungerPinned(GameTestHelper helper) {
        FoodData food = new FoodData();
        food.eat(20, 1.0f);
        FoodRules.pinVanillaFood(food);
        helper.assertTrue(food.getFoodLevel() < 18, "pinned food level must be below vanilla regen (18)");
        helper.assertTrue(food.hasEnoughFood(), "pinned food level must still allow sprinting");
        helper.assertTrue(food.getSaturationLevel() == 0f, "pinned saturation must be 0");
        helper.succeed();
    }

    private static void bodyStateSurvivesSave(GameTestHelper helper) {
        BodyParams p = params();
        BodyState s = fresh(p);
        s.setBlood(3210f);
        s.setShock(42f);
        s.setEnergy(1234f);
        s.setWater(2345f);
        s.setStomach(500f);
        s.setStamina(55f);
        s.setUnconsciousTicks(77);
        CompoundTag saved = (CompoundTag) BodyState.CODEC.codec().encodeStart(NbtOps.INSTANCE, s).getOrThrow();
        BodyState loaded = BodyState.CODEC.codec().parse(NbtOps.INSTANCE, saved).getOrThrow();
        helper.assertTrue(loaded.isInitialized(), "initialised flag survives");
        helper.assertTrue(loaded.blood() == 3210f && loaded.shock() == 42f && loaded.energy() == 1234f
                && loaded.water() == 2345f && loaded.stomach() == 500f && loaded.stamina() == 55f
                && loaded.unconsciousTicks() == 77, "every stat survives a save and load");
        helper.succeed();
    }

    private static void bleedingOutKills(GameTestHelper helper) {
        ServerPlayer player = survivor(helper);
        try {
            BodyParams p = params();
            BodyState s = player.getData(WastelineAttachments.BODY);
            s.setBlood(p.bloodDeathThreshold() - 1f);
            BodyRules.tick(player, s, p);
            helper.assertTrue(player.isDeadOrDying(), "blood below the threshold must kill");
            helper.succeed();
        } finally {
            remove(player);
        }
    }

    private static void killingLogoutBodyMarksOwner(GameTestHelper helper) {
        ServerPlayer player = survivor(helper);
        try {
            Entity body = LogoutBodies.spawnBody(player, 15);
            helper.assertTrue(body != null && body.getType() == EntityType.MANNEQUIN, "a mannequin body must spawn");
            helper.assertTrue(body.hasData(WastelineAttachments.LOGOUT_BODY)
                    && body.getData(WastelineAttachments.LOGOUT_BODY).owner().equals(player.getUUID()),
                    "the body must be tagged with its owner");
            helper.assertTrue(body.position().distanceTo(player.position()) < 0.01, "the body stands where the player was");
            body.kill(helper.getLevel());
            LogoutBodyLedger ledger = LogoutBodyLedger.get(helper.getLevel().getServer());
            helper.assertTrue(ledger.takeKilled(player.getUUID()), "killing the body marks the owner as killed while away");
            helper.assertTrue(ledger.takeBody(player.getUUID()) == null, "a killed body is no longer tracked");
            helper.succeed();
        } finally {
            remove(player);
        }
    }

    private static void starvationKills(GameTestHelper helper) {
        ServerPlayer player = survivor(helper);
        try {
            BodyParams p = params();
            BodyState s = player.getData(WastelineAttachments.BODY);
            s.setEnergy(0f);
            s.setWater(0f);
            player.setHealth(1f);
            int limit = (int) Math.ceil(20f / Math.max(1e-4f, p.starvationDamage())) + 40;
            for (int i = 0; i < limit && player.isAlive(); i++) {
                BodyRules.tick(player, s, p);
            }
            helper.assertTrue(player.isDeadOrDying(), "starving at low health must kill at 0 health");
            helper.succeed();
        } finally {
            remove(player);
        }
    }
}
