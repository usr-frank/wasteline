package com.wasteline.food;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.wasteline.WastelineMod;
import com.wasteline.body.BodyEvents;
import com.wasteline.body.BodyState;
import com.wasteline.config.WastelineConfig;
import com.wasteline.medical.MedicalEvents;
import com.wasteline.medical.MedicalRules;
import com.wasteline.registry.WastelineAttachments;
import com.wasteline.registry.WastelineDataMaps;
import com.wasteline.registry.WastelineItems;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.inventory.SmokerMenu;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Food decay in the inventory, smoked (dried) food, chlorine tablets and drinking from rivers. */
@EventBusSubscriber(modid = WastelineMod.MOD_ID)
public final class FoodEvents {
    /** How often a survivor's inventory is checked for ageing food. */
    public static final int SCAN_TICKS = 100;
    private static final Map<UUID, Long> LAST_SIP = new ConcurrentHashMap<>();

    private FoodEvents() {
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % SCAN_TICKS != 0
                || player.isCreative() || player.isSpectator()) {
            return;
        }
        long now = player.level().getGameTime();
        double dried = WastelineConfig.DRIED_SHELF_MULTIPLIER.get();
        long extra = Math.round(SCAN_TICKS * (WastelineConfig.INVENTORY_DECAY_MULTIPLIER.get() - 1.0));
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            FoodDecay.update(inv.getItem(i), now, extra, dried);
        }
    }

    /** Food taken out of a smoker is dried: it keeps much longer. */
    @SubscribeEvent
    static void onSmelted(PlayerEvent.ItemSmeltedEvent event) {
        ItemStack out = event.getSmelting();
        if (event.getEntity().containerMenu instanceof SmokerMenu && FoodDecay.perishable(out) != null) {
            out.set(WastelineItems.FOOD_STATE.get(), FoodState.made(FoodState.Kind.DRIED, event.getEntity().level().getGameTime()));
        }
    }

    /** Rotten food can't be eaten by accident: you have to sneak to eat it. */
    @SubscribeEvent
    static void onStartEating(LivingEntityUseItemEvent.Start event) {
        if (event.getEntity() instanceof Player player && FoodDecay.isRotten(event.getItem()) && !player.isShiftKeyDown()
                && !player.isCreative()) {
            event.setCanceled(true);
            if (player instanceof ServerPlayer sp) {
                sp.sendSystemMessage(Component.translatable("message.wasteline.food_is_rotten"), true);
            }
        }
    }

    /** Sneak and use a water bucket to drink it (river water: unsafe). The bucket is emptied. */
    @SubscribeEvent
    static void onUseBucket(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        if (!event.getItemStack().is(Items.WATER_BUCKET) || !player.isShiftKeyDown() || player.isCreative() || player.isSpectator()) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        if (player instanceof ServerPlayer sp) {
            drinkBucket(sp, event.getHand());
        }
    }

    /** Drinks the water bucket in {@code hand}: water and stomach volume, a cholera risk, an empty bucket back. */
    public static void drinkBucket(ServerPlayer sp, net.minecraft.world.InteractionHand hand) {
        float water = WastelineConfig.BUCKET_DRINK_WATER.get().floatValue();
        BodyState body = sp.getData(WastelineAttachments.BODY);
        if (com.wasteline.body.FoodRules.consume(body, BodyEvents.params(), new WastelineDataMaps.Nutrition(0f, water, water))) {
            com.wasteline.body.FoodRules.vomitEffects(sp);
        }
        MedicalRules.expose(sp.getData(WastelineAttachments.MEDICAL), MedicalEvents.params(),
                WastelineMod.id("cholera"), WastelineConfig.SOURCE_CHOLERA_CHANCE.get(), sp.getRandom());
        sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.GENERIC_DRINK, SoundSource.PLAYERS, 1f, 0.9f);
        sp.setItemInHand(hand, net.minecraft.world.item.ItemUtils.createFilledResult(
                sp.getItemInHand(hand), sp, new ItemStack(Items.BUCKET)));
        sp.syncData(WastelineAttachments.BODY);
    }

    /** Chlorine tablets purify the water bottle held in the other hand. */
    @SubscribeEvent
    static void onFinish(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !event.getItem().is(WastelineItems.CHLORINE_TABLETS.get())) {
            return;
        }
        InteractionHand other = player.getUsedItemHand() == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        ItemStack bottle = player.getItemInHand(other);
        if (isUnsafeWater(bottle)) {
            bottle.set(WastelineItems.WATER_SAFE.get(), true);
            player.sendSystemMessage(Component.translatable("message.wasteline.water_purified"));
        } else {
            player.sendSystemMessage(Component.translatable("message.wasteline.no_water_to_purify"));
            ItemStack back = event.getResultStack();
            if (back.isEmpty()) {
                event.setResultStack(event.getItem().copyWithCount(1));
            } else {
                back.grow(1);
            }
        }
    }

    public static boolean isWaterBottle(ItemStack stack) {
        PotionContents c = stack.get(DataComponents.POTION_CONTENTS);
        return stack.is(Items.POTION) && c != null && c.is(Potions.WATER);
    }

    public static boolean isUnsafeWater(ItemStack stack) {
        return isWaterBottle(stack) && !stack.getOrDefault(WastelineItems.WATER_SAFE.get(), false);
    }

    /** Sneak and use an empty hand on water: drink straight from it (unsafe). Server re-checks everything. */
    public static void drinkFromSource(ServerPlayer player) {
        if (!player.isShiftKeyDown() || !player.getMainHandItem().isEmpty() || player.isCreative() || player.isSpectator()) {
            return;
        }
        long now = player.level().getGameTime();
        if (now - LAST_SIP.getOrDefault(player.getUUID(), 0L) < 20) {
            return;
        }
        HitResult hit = player.pick(player.blockInteractionRange(), 1f, true);
        if (!(hit instanceof BlockHitResult bh) || hit.getType() != HitResult.Type.BLOCK
                || !player.level().getFluidState(bh.getBlockPos()).is(Fluids.WATER)) {
            return;
        }
        LAST_SIP.put(player.getUUID(), now);
        BodyState body = player.getData(WastelineAttachments.BODY);
        body.setWater(Math.min(BodyEvents.params().maxWater(),
                body.water() + WastelineConfig.SOURCE_DRINK_WATER.get().floatValue()));
        body.setStomach(body.stomach() + WastelineConfig.SOURCE_DRINK_WATER.get().floatValue());
        MedicalRules.expose(player.getData(WastelineAttachments.MEDICAL), MedicalEvents.params(),
                WastelineMod.id("cholera"), WastelineConfig.SOURCE_CHOLERA_CHANCE.get(), player.getRandom());
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.GENERIC_DRINK, SoundSource.PLAYERS, 0.8f, 1f);
        player.syncData(WastelineAttachments.BODY);
    }

    public static void forget(UUID player) {
        LAST_SIP.remove(player);
    }
}
