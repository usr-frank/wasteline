package com.wasteline.food;

import org.jetbrains.annotations.Nullable;

import com.wasteline.registry.WastelineDataMaps;
import com.wasteline.registry.WastelineDataMaps.Perishable;
import com.wasteline.registry.WastelineItems;

import net.minecraft.world.item.ItemStack;

/** Pure food decay rules: stamping, ageing and rotting perishable stacks. */
public final class FoodDecay {
    private FoodDecay() {
    }

    public static @Nullable Perishable perishable(ItemStack stack) {
        return stack.isEmpty() ? null : stack.typeHolder().getData(WastelineDataMaps.PERISHABLE);
    }

    /** Shelf life in ticks for this state (dried food keeps {@code driedMultiplier} times longer). */
    public static long shelfTicks(Perishable p, FoodState.Kind kind, double driedMultiplier) {
        double ticks = p.shelfLifeSeconds() * 20.0;
        return (long) (kind == FoodState.Kind.DRIED ? ticks * driedMultiplier : ticks);
    }

    /**
     * Updates one stack: stamps fresh food on first sight, ages it {@code extraTicks} beyond the
     * clock (carried food ages faster), and turns it rotten past its shelf life. Returns true if changed.
     */
    public static boolean update(ItemStack stack, long gameTime, long extraTicks, double driedMultiplier) {
        Perishable p = perishable(stack);
        if (p == null) {
            return false;
        }
        FoodState state = stack.get(WastelineItems.FOOD_STATE.get());
        if (state == null) {
            stack.set(WastelineItems.FOOD_STATE.get(), FoodState.made(p.kind(), gameTime));
            return true;
        }
        if (state.kind() == FoodState.Kind.ROTTEN) {
            return false;
        }
        boolean changed = false;
        if (extraTicks > 0) {
            state = new FoodState(state.kind(), state.madeAt() - extraTicks);
            changed = true;
        }
        if (gameTime - state.madeAt() >= shelfTicks(p, state.kind(), driedMultiplier)) {
            state = state.withKind(FoodState.Kind.ROTTEN);
            changed = true;
        }
        if (changed) {
            stack.set(WastelineItems.FOOD_STATE.get(), state);
        }
        return changed;
    }

    public static boolean isRotten(ItemStack stack) {
        FoodState s = stack.get(WastelineItems.FOOD_STATE.get());
        return s != null && s.kind() == FoodState.Kind.ROTTEN;
    }

    /** 0 (just made) to 1 (about to rot), for tooltips. */
    public static float freshnessUsed(ItemStack stack, long gameTime, double driedMultiplier) {
        Perishable p = perishable(stack);
        FoodState s = stack.get(WastelineItems.FOOD_STATE.get());
        if (p == null || s == null) {
            return 0f;
        }
        if (s.kind() == FoodState.Kind.ROTTEN) {
            return 1f;
        }
        return Math.clamp((float) (gameTime - s.madeAt()) / shelfTicks(p, s.kind(), driedMultiplier), 0f, 1f);
    }
}
