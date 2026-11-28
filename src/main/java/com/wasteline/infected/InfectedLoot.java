package com.wasteline.infected;

import java.util.List;

import com.wasteline.scarcity.ScarcityData;
import com.wasteline.scarcity.ScarcityData.LootType;

import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/** What an infected may carry, drawn from the Scarcity Engine's loot types of the matching usage. */
public final class InfectedLoot {
    private InfectedLoot() {
    }

    /** The loot usage that fits each kind of infected. */
    public static String usage(InfectedKind kind) {
        return switch (kind) {
            case POLICE -> "police";
            case SOLDIER, ARMORED -> "military";
            case HAZMAT -> "medic";
            default -> "town";
        };
    }

    /** One random item of the kind's usage (smallest stack the loot type spawns), or empty if none. */
    public static ItemStack roll(InfectedKind kind, RandomSource random) {
        String usage = usage(kind);
        List<LootType> fits = ScarcityData.lootTypes().values().stream()
                .filter(t -> t.usage().contains(usage)).toList();
        if (fits.isEmpty()) {
            return ItemStack.EMPTY;
        }
        LootType t = fits.get(random.nextInt(fits.size()));
        ItemStack stack = t.item().create();
        stack.setCount(Math.max(1, Math.min(t.quantityMin(), stack.getMaxStackSize())));
        return stack;
    }
}
