package com.wasteline.client;

import com.wasteline.WastelineMod;
import com.wasteline.medical.BloodType;
import com.wasteline.registry.WastelineDataMaps;
import com.wasteline.registry.WastelineItems;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Tooltip lines for WASTELINE items (client only). */
@EventBusSubscriber(modid = WastelineMod.MOD_ID, value = Dist.CLIENT)
public final class ItemTooltips {
    private ItemTooltips() {
    }

    @SubscribeEvent
    static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        BloodType type = stack.get(WastelineItems.BLOOD_TYPE.get());
        if (type != null) {
            event.getToolTip().add(Component.translatable("tooltip.wasteline.blood_type", type.label())
                    .withStyle(ChatFormatting.RED));
        }
        if (stack.typeHolder().getData(WastelineDataMaps.MEDICAL_USE) != null) {
            event.getToolTip().add(Component.translatable("tooltip.wasteline.medical_hint")
                    .withStyle(ChatFormatting.GRAY));
        }
    }
}
