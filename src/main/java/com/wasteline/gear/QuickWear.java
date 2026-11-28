package com.wasteline.gear;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.wasteline.WastelineMod;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;

/**
 * Right-click clothing that goes in a Curios slot (gloves, vest, belt, backpack, sunglasses, bandana,
 * gas mask) to put it on, like vanilla armor. If the slot is taken, the two swap.
 */
@EventBusSubscriber(modid = WastelineMod.MOD_ID)
public final class QuickWear {
    /** Curios slots WASTELINE uses, each with its item tag (data/curios/tags/item/<slot>.json). */
    private static final List<String> SLOTS = List.of("hands", "body", "belt", "back", "eyes", "face");

    private QuickWear() {
    }

    /** The Curios slot an item is worn in, or null if it isn't Curios clothing. */
    public static @Nullable String slotFor(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        for (String slot : SLOTS) {
            if (stack.is(TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("curios", slot)))) {
                return slot;
            }
        }
        return null;
    }

    @SubscribeEvent
    static void onRightClick(PlayerInteractEvent.RightClickItem event) {
        ItemStack held = event.getItemStack();
        String slot = slotFor(held);
        if (slot == null || event.getEntity().isSecondaryUseActive()) {
            return; // sneak + use keeps the item's own behaviour (e.g. fitting a gas mask filter)
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getEntity() instanceof ServerPlayer player) {
            wear(player, held, slot);
        }
    }

    /** Moves one item from the hand into its Curios slot (swapping with what's there). True if it was worn. */
    public static boolean wear(ServerPlayer player, ItemStack held, String slot) {
        var inventory = CuriosApi.getCuriosInventory(player);
        if (inventory.isEmpty()) {
            return false;
        }
        var handler = inventory.get().getStacksHandler(slot);
        if (handler.isEmpty() || handler.get().getSlots() == 0) {
            return false;
        }
        IDynamicStackHandler stacks = handler.get().getStacks();
        int target = 0;
        for (int i = 0; i < stacks.getSlots(); i++) {
            if (stacks.getStackInSlot(i).isEmpty()) {
                target = i;
                break;
            }
        }
        ItemStack old = stacks.getStackInSlot(target).copy();
        stacks.setStackInSlot(target, held.copyWithCount(1));
        held.shrink(1);
        if (!old.isEmpty() && !player.getInventory().add(old)) {
            player.drop(old, false);
        }
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ARMOR_EQUIP_LEATHER, SoundSource.PLAYERS, 0.8f, 1f);
        player.sendSystemMessage(Component.translatable("message.wasteline.now_wearing",
                stacks.getStackInSlot(target).getHoverName()), true);
        return true;
    }
}
