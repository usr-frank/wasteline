package com.wasteline.body;

import com.wasteline.config.WastelineConfig;
import com.wasteline.registry.WastelineDataMaps;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Stamina use and recovery, and the carry-weight penalty on maximum stamina. */
public final class StaminaRules {
    /** Carried weight is re-counted this often (inventory scans are not free). */
    private static final int WEIGHT_RECOUNT_TICKS = 20;

    private StaminaRules() {
    }

    /** Maximum stamina for a given load: drops {@code penaltyPerKg} per kg above the free allowance. */
    public static float maxStaminaFor(float carriedKg, BodyParams p) {
        float over = Math.max(0f, carriedKg - p.freeCarryKg());
        return Math.max(p.minMaxStamina(), p.maxStamina() - over * p.penaltyPerKg());
    }

    /** Total weight of everything the player carries, worn items included. */
    public static float carriedKg(Player player) {
        int defaultGrams = WastelineConfig.DEFAULT_ITEM_GRAMS.get();
        Inventory inv = player.getInventory();
        long grams = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            grams += stackGrams(stack, defaultGrams);
        }
        // Worn Curios items (gloves, vest, backpack...) and whatever is inside backpacks.
        var curios = top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(player);
        if (curios.isPresent()) {
            var equipped = curios.get().getEquippedCurios();
            for (int i = 0; i < equipped.getSlots(); i++) {
                grams += stackGrams(equipped.getStackInSlot(i), defaultGrams);
            }
        }
        return grams / 1000f;
    }

    /** Weight of a stack, including the contents of a backpack. */
    private static long stackGrams(ItemStack stack, int defaultGrams) {
        if (stack.isEmpty()) {
            return 0;
        }
        long grams = (long) gramsOf(stack, defaultGrams) * stack.getCount();
        for (ItemStack inside : com.wasteline.gear.Backpacks.contents(stack)) {
            grams += (long) gramsOf(inside, defaultGrams) * inside.getCount();
        }
        return grams;
    }

    public static int gramsOf(ItemStack stack, int defaultGrams) {
        WastelineDataMaps.ItemWeight w = stack.typeHolder().getData(WastelineDataMaps.ITEM_WEIGHT);
        return w != null ? w.grams() : defaultGrams;
    }

    static void tick(ServerPlayer player, BodyState s, BodyParams p) {
        if (player.tickCount % WEIGHT_RECOUNT_TICKS == 0) {
            float kg = carriedKg(player);
            s.setLoad(maxStaminaFor(kg, p), kg);
        }
        applyTick(s, p, player.isSprinting());
        if (s.isExhausted() && player.isSprinting()) {
            player.setSprinting(false);
        }
    }

    /** One tick of stamina for a survivor who is or isn't sprinting. Side-effect free apart from {@code s}. */
    public static void applyTick(BodyState s, BodyParams p, boolean sprinting) {
        float max = s.maxStamina();
        if (sprinting && !s.isExhausted()) {
            s.setStamina(s.stamina() - p.sprintCost() * BodyRules.TICK_SECONDS);
            if (s.stamina() <= 0f) {
                s.setExhausted(true);
            }
        } else {
            s.setStamina(s.stamina() + p.staminaRegen() * BodyRules.TICK_SECONDS);
        }
        s.setStamina(Math.min(max, s.stamina()));
        if (s.isExhausted() && s.stamina() >= Math.min(p.sprintResumeStamina(), max)) {
            s.setExhausted(false);
        }
    }

    public static void onJump(BodyState s, BodyParams p) {
        s.setStamina(s.stamina() - p.jumpCost());
        if (s.stamina() <= 0f) {
            s.setExhausted(true);
        }
    }
}
