package com.wasteline.client;

import java.util.List;

import com.wasteline.WastelineMod;
import com.wasteline.config.WastelineConfig;
import com.wasteline.food.FoodDecay;
import com.wasteline.food.FoodEvents;
import com.wasteline.food.FoodState;
import com.wasteline.gear.ItemCondition;
import com.wasteline.gear.Wetness;
import com.wasteline.medical.BloodType;
import com.wasteline.registry.WastelineDataMaps;
import com.wasteline.registry.WastelineItems;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Tooltip lines for WASTELINE items and states (client only, read-only). */
@EventBusSubscriber(modid = WastelineMod.MOD_ID, value = Dist.CLIENT)
public final class ItemTooltips {
    private ItemTooltips() {
    }

    @SubscribeEvent
    static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        List<Component> tip = event.getToolTip();

        BloodType type = stack.get(WastelineItems.BLOOD_TYPE.get());
        if (type != null) {
            tip.add(Component.translatable("tooltip.wasteline.blood_type", type.label()).withStyle(ChatFormatting.RED));
        }
        var medical = stack.typeHolder().getData(WastelineDataMaps.MEDICAL_USE);
        if (medical != null) {
            if (medical.dressing().isPresent()) {
                tip.add(Component.translatable("tooltip.wasteline.stops_bleeding").withStyle(ChatFormatting.GRAY));
            }
            tip.add(Component.translatable("tooltip.wasteline.medical_hint").withStyle(ChatFormatting.GRAY));
        }
        if (com.wasteline.gear.QuickWear.slotFor(stack) != null) {
            tip.add(Component.translatable("tooltip.wasteline.right_click_wear").withStyle(ChatFormatting.GRAY));
        }
        if (com.wasteline.vehicle.CarRules.isPart(stack)) {
            tip.add(Component.translatable("tooltip.wasteline.car_part").withStyle(ChatFormatting.GRAY));
        }

        WastelineDataMaps.Clothing clothing = stack.typeHolder().getData(WastelineDataMaps.CLOTHING);
        boolean showsCondition = clothing != null || stack.isDamageableItem()
                || stack.has(WastelineItems.CONDITION.get());
        if (showsCondition) {
            ItemCondition.State s = ItemCondition.stateOf(stack);
            tip.add(Component.translatable(s.translationKey()).withStyle(s.color));
        }
        if (clothing != null) {
            if (clothing.insulation() > 0f) {
                tip.add(Component.translatable("tooltip.wasteline.insulation", Math.round(clothing.insulation() * 100))
                        .withStyle(ChatFormatting.GRAY));
            }
            if (clothing.waterproof() > 0f) {
                tip.add(Component.translatable("tooltip.wasteline.waterproof", Math.round(clothing.waterproof() * 100))
                        .withStyle(ChatFormatting.GRAY));
            }
            if (clothing.cargo() > 0) {
                tip.add(Component.translatable("tooltip.wasteline.cargo", clothing.cargo()).withStyle(ChatFormatting.GRAY));
            }
            Wetness w = Wetness.of(Wetness.get(stack));
            if (w != Wetness.DRY) {
                tip.add(Component.translatable(w.translationKey()).withStyle(ChatFormatting.AQUA));
            }
        }

        Integer channel = stack.get(WastelineItems.RADIO_CHANNEL.get());
        if (stack.is(WastelineItems.RADIO.get())) {
            tip.add((channel == null || channel == 0 ? Component.translatable("tooltip.wasteline.radio_off")
                    : Component.translatable("tooltip.wasteline.radio_channel", channel)).withStyle(ChatFormatting.GRAY));
        }
        Float fuel = stack.get(WastelineItems.FUEL.get());
        if (fuel != null) {
            tip.add(Component.translatable("tooltip.wasteline.fuel", Math.round(fuel)).withStyle(ChatFormatting.GOLD));
        }
        Float filter = stack.get(WastelineItems.FILTER_LIFE.get());
        if (filter != null) {
            tip.add(Component.translatable("tooltip.wasteline.filter_life", Math.round(filter))
                    .withStyle(filter > 0 ? ChatFormatting.GRAY : ChatFormatting.RED));
        }

        FoodState food = stack.get(WastelineItems.FOOD_STATE.get());
        if (food != null && Minecraft.getInstance().level != null) {
            long now = Minecraft.getInstance().level.getGameTime();
            float used = FoodDecay.freshnessUsed(stack, now, WastelineConfig.DRIED_SHELF_MULTIPLIER.get());
            String fresh = food.kind() == FoodState.Kind.ROTTEN ? "rotten" : used < 0.5f ? "fresh" : used < 0.85f ? "stale" : "spoiling";
            ChatFormatting color = switch (fresh) {
                case "fresh" -> ChatFormatting.GREEN;
                case "stale" -> ChatFormatting.YELLOW;
                case "spoiling" -> ChatFormatting.GOLD;
                default -> ChatFormatting.DARK_RED;
            };
            tip.add(Component.translatable("food_state.wasteline." + food.kind().getSerializedName())
                    .append(", ").append(Component.translatable("freshness.wasteline." + fresh)).withStyle(color));
        }

        if (FoodEvents.isWaterBottle(stack)) {
            boolean safe = stack.getOrDefault(WastelineItems.WATER_SAFE.get(), false);
            tip.add(Component.translatable(safe ? "tooltip.wasteline.water_safe" : "tooltip.wasteline.water_unsafe")
                    .withStyle(safe ? ChatFormatting.AQUA : ChatFormatting.GOLD));
        }
    }
}
