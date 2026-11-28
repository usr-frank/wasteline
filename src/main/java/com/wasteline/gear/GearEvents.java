package com.wasteline.gear;

import com.wasteline.WastelineMod;
import com.wasteline.registry.WastelineDataMaps;
import com.wasteline.registry.WastelineDataMaps.RepairKit;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;

/** Repair kits: hold use with the kit, the item to repair in the other hand. */
@EventBusSubscriber(modid = WastelineMod.MOD_ID)
public final class GearEvents {
    /** Guns a weapon cleaning kit can service (TaCZ guns are listed as optional entries). */
    public static final net.minecraft.tags.TagKey<net.minecraft.world.item.Item> GUNS =
            net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, WastelineMod.id("guns"));

    private GearEvents() {
    }

    /** Whether a kit of this target type can work on the item. */
    public static boolean canRepair(RepairKit kit, ItemStack item) {
        if (item.isEmpty()) {
            return false;
        }
        boolean clothing = item.typeHolder().getData(WastelineDataMaps.CLOTHING) != null && !item.isDamageableItem();
        boolean blade = item.isDamageableItem()
                && (item.is(ItemTags.SWORDS) || item.is(ItemTags.AXES) || item.is(ItemTags.SPEARS));
        boolean gun = item.is(GUNS);
        return switch (kit.target()) {
            case "clothing" -> clothing;
            case "blades" -> blade;
            case "guns" -> gun;
            case "any" -> clothing || item.isDamageableItem();
            default -> false;
        };
    }

    /** Repairs the item. Returns false if it can't be helped (wrong kind, or already at the kit's cap). */
    public static boolean repair(RepairKit kit, ItemStack item) {
        if (!canRepair(kit, item)) {
            return false;
        }
        int now = ItemCondition.of(item);
        if (now >= kit.cap()) {
            return false;
        }
        ItemCondition.set(item, Math.min(kit.cap(), now + kit.amount()));
        return true;
    }

    @SubscribeEvent
    static void onFinish(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ItemStack kitStack = event.getItem();
        RepairKit kit = kitStack.typeHolder().getData(WastelineDataMaps.REPAIR_KIT);
        if (kit == null) {
            return;
        }
        InteractionHand other = player.getUsedItemHand() == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        boolean repaired = repair(kit, player.getItemInHand(other));
        player.sendSystemMessage(Component.translatable(repaired ? "message.wasteline.repaired" : "message.wasteline.cannot_repair"));
        // The use consumed the kit; put it back, one use more worn (or gone if it was on its last use).
        ItemStack kitBack = kitStack.copyWithCount(1);
        if (repaired && !player.isCreative()) {
            kitBack.setDamageValue(kitBack.getDamageValue() + 1);
            if (kitBack.getDamageValue() >= kitBack.getMaxDamage()) {
                kitBack = ItemStack.EMPTY;
            }
        }
        event.setResultStack(kitBack);
    }
}
