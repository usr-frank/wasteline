package com.wasteline.body;

import org.jetbrains.annotations.Nullable;

import com.wasteline.config.WastelineConfig;
import com.wasteline.registry.WastelineDataMaps;
import com.wasteline.registry.WastelineDataMaps.Nutrition;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;

/** Eating and drinking: the stomach replaces vanilla hunger. */
public final class FoodRules {
    /**
     * Vanilla food level is pinned here: high enough to sprint (needs &gt; 6), too low
     * for vanilla regeneration (needs 18+), and above starvation (0).
     */
    public static final int PINNED_FOOD_LEVEL = 17;

    private FoodRules() {
    }

    /** Neutralises vanilla hunger so only WASTELINE's stats matter. */
    public static void pinVanillaFood(FoodData food) {
        food.setFoodLevel(PINNED_FOOD_LEVEL);
        food.setSaturation(0f);
    }

    /** What an item gives when consumed, or null if it isn't food or drink. */
    public static @Nullable Nutrition nutritionOf(ItemStack stack) {
        Nutrition n = baseNutritionOf(stack);
        if (n != null && com.wasteline.food.FoodDecay.isRotten(stack)) {
            float k = WastelineConfig.ROTTEN_NUTRITION.get().floatValue();
            return new Nutrition(n.energy() * k, n.water() * k, n.volume());
        }
        return n;
    }

    private static @Nullable Nutrition baseNutritionOf(ItemStack stack) {
        Nutrition mapped = stack.typeHolder().getData(WastelineDataMaps.NUTRITION);
        if (mapped != null) {
            return mapped;
        }
        FoodProperties food = stack.get(DataComponents.FOOD);
        if (food == null) {
            return null;
        }
        return new Nutrition(
                (float) (food.nutrition() * WastelineConfig.ENERGY_PER_NUTRITION.get()),
                (float) (food.nutrition() * WastelineConfig.WATER_PER_NUTRITION.get()),
                (float) (food.nutrition() * WastelineConfig.VOLUME_PER_NUTRITION.get()));
    }

    /** Applies a meal or drink. Returns true if the survivor vomited. */
    public static boolean consume(BodyState s, BodyParams p, Nutrition n) {
        s.setEnergy(Math.min(p.maxEnergy(), s.energy() + n.energy()));
        s.setWater(Math.min(p.maxWater(), s.water() + n.water()));
        s.setStomach(s.stomach() + n.volume());
        if (s.stomach() > p.stomachCapacity()) {
            s.setEnergy(s.energy() - p.vomitEnergyLoss());
            s.setWater(s.water() - p.vomitWaterLoss());
            s.setStomach(0f);
            return true;
        }
        return false;
    }

    /** Sound, nausea and a message for a survivor who just vomited. */
    public static void vomitEffects(ServerPlayer player) {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 1.0f, 0.5f);
        player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 100));
        player.sendSystemMessage(Component.translatable("message.wasteline.vomit"));
    }
}
