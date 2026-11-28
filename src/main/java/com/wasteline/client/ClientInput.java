package com.wasteline.client;

import org.lwjgl.glfw.GLFW;

import com.wasteline.WastelineMod;
import com.wasteline.network.WastelinePayloads;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Client input: the backpack key, and sneak + use on water with an empty hand to drink. */
@EventBusSubscriber(modid = WastelineMod.MOD_ID, value = Dist.CLIENT)
public final class ClientInput {
    public static final KeyMapping.Category CATEGORY = new KeyMapping.Category(WastelineMod.id("main"));
    public static final KeyMapping OPEN_BACKPACK =
            new KeyMapping("key.wasteline.open_backpack", GLFW.GLFW_KEY_B, CATEGORY);

    private ClientInput() {
    }

    @SubscribeEvent
    static void registerKeys(RegisterKeyMappingsEvent event) {
        event.registerCategory(CATEGORY);
        event.register(OPEN_BACKPACK);
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        while (OPEN_BACKPACK.consumeClick()) {
            if (mc.player != null && mc.screen == null) {
                ClientPacketDistributor.sendToServer(new WastelinePayloads.OpenBackpack());
            }
        }
        // Steering: like a boat, the driver's client moves the car.
        if (mc.player != null && mc.player.getVehicle() instanceof com.wasteline.vehicle.Car car
                && car.getControllingPassenger() == mc.player) {
            var keys = mc.player.input.keyPresses;
            car.setInput(keys.left(), keys.right(), keys.forward(), keys.backward());
        }
    }

    @SubscribeEvent
    static void onUseEmptyHand(PlayerInteractEvent.RightClickEmpty event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getEntity().isShiftKeyDown()) {
            return;
        }
        HitResult hit = event.getEntity().pick(event.getEntity().blockInteractionRange(), 1f, true);
        if (hit instanceof BlockHitResult bh && hit.getType() == HitResult.Type.BLOCK
                && event.getLevel().getFluidState(bh.getBlockPos()).is(Fluids.WATER)) {
            ClientPacketDistributor.sendToServer(new WastelinePayloads.DrinkFromSource());
        }
    }
}
