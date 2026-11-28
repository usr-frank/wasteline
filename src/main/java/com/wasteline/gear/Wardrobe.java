package com.wasteline.gear;

import java.util.ArrayList;
import java.util.List;

import com.wasteline.registry.WastelineDataMaps;
import com.wasteline.registry.WastelineDataMaps.Clothing;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import top.theillusivec4.curios.api.CuriosApi;

/** Everything a survivor wears that counts as clothing: armor slots plus Curios slots. */
public final class Wardrobe {
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    /** A worn piece and its clothing stats. The stack is the live one: changes to it stick. */
    public record Worn(ItemStack stack, Clothing clothing) {
    }

    private Wardrobe() {
    }

    public static List<Worn> worn(LivingEntity entity) {
        List<Worn> out = new ArrayList<>();
        for (EquipmentSlot slot : ARMOR) {
            add(out, entity.getItemBySlot(slot));
        }
        CuriosApi.getCuriosInventory(entity).ifPresent(handler -> {
            IItemHandler equipped = handler.getEquippedCurios();
            for (int i = 0; i < equipped.getSlots(); i++) {
                add(out, equipped.getStackInSlot(i));
            }
        });
        return out;
    }

    private static void add(List<Worn> out, ItemStack stack) {
        if (!stack.isEmpty()) {
            Clothing c = stack.typeHolder().getData(WastelineDataMaps.CLOTHING);
            if (c != null) {
                out.add(new Worn(stack, c));
            }
        }
    }

    /** Insulation a piece gives right now: base x condition multiplier x wetness multiplier. */
    public static float insulationOf(ItemStack stack, Clothing clothing) {
        return clothing.insulation()
                * ItemCondition.stateOf(stack).insulationMultiplier
                * Wetness.of(Wetness.get(stack)).insulationMultiplier;
    }

    public static float totalInsulation(List<Worn> worn) {
        float total = 0f;
        for (Worn w : worn) {
            total += insulationOf(w.stack(), w.clothing());
        }
        return total;
    }

    /** How much rain reaches the skin: 1 - the best waterproofing on the torso or head. */
    public static float rainThrough(LivingEntity entity) {
        float best = 0f;
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.CHEST, EquipmentSlot.HEAD}) {
            ItemStack s = entity.getItemBySlot(slot);
            Clothing c = s.isEmpty() ? null : s.typeHolder().getData(WastelineDataMaps.CLOTHING);
            if (c != null && ItemCondition.of(s) > 0) {
                best = Math.max(best, c.waterproof());
            }
        }
        return 1f - best;
    }
}
