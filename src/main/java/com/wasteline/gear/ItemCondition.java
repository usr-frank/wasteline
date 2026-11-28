package com.wasteline.gear;

import com.wasteline.registry.WastelineItems;

import net.minecraft.ChatFormatting;
import net.minecraft.world.item.ItemStack;

/**
 * Item condition from 0 to 100, shown as one of five states. Items with vanilla
 * durability use their durability; everything else uses the {@code wasteline:condition}
 * component (absent = 100, pristine).
 */
public final class ItemCondition {

    public enum State {
        PRISTINE(70, 1.0f, ChatFormatting.GREEN),
        WORN(50, 0.9f, ChatFormatting.YELLOW),
        DAMAGED(30, 0.8f, ChatFormatting.GOLD),
        BADLY_DAMAGED(1, 0.5f, ChatFormatting.RED),
        RUINED(0, 0.0f, ChatFormatting.DARK_RED);

        public final int minCondition;
        /** Share of a clothing piece's insulation that still works in this state. */
        public final float insulationMultiplier;
        public final ChatFormatting color;

        State(int minCondition, float insulationMultiplier, ChatFormatting color) {
            this.minCondition = minCondition;
            this.insulationMultiplier = insulationMultiplier;
            this.color = color;
        }

        public String translationKey() {
            return "condition.wasteline." + name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    private ItemCondition() {
    }

    public static int of(ItemStack stack) {
        if (stack.isDamageableItem() && stack.getMaxDamage() > 0) {
            return Math.round(100f * (1f - (float) stack.getDamageValue() / stack.getMaxDamage()));
        }
        return stack.getOrDefault(WastelineItems.CONDITION.get(), 100);
    }

    public static State state(int condition) {
        for (State s : State.values()) {
            if (condition >= s.minCondition) {
                return s;
            }
        }
        return State.RUINED;
    }

    public static State stateOf(ItemStack stack) {
        return state(of(stack));
    }

    /** Sets the condition (durability for damageable items). */
    public static void set(ItemStack stack, int condition) {
        int c = Math.clamp(condition, 0, 100);
        if (stack.isDamageableItem() && stack.getMaxDamage() > 0) {
            stack.setDamageValue(Math.round(stack.getMaxDamage() * (1f - c / 100f)));
        } else {
            stack.set(WastelineItems.CONDITION.get(), c);
        }
    }
}
