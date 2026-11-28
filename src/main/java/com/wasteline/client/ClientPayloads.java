package com.wasteline.client;

import com.wasteline.WastelineMod;
import com.wasteline.network.WastelinePayloads;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

/** Client-side handlers for server-to-client payloads. */
@EventBusSubscriber(modid = WastelineMod.MOD_ID, value = Dist.CLIENT)
public final class ClientPayloads {
    private ClientPayloads() {
    }

    @SubscribeEvent
    static void register(RegisterClientPayloadHandlersEvent event) {
        event.register(WastelinePayloads.OpenLockScreen.TYPE, (payload, context) ->
                Minecraft.getInstance().setScreen(new LockScreen(payload.pos(), payload.set(), payload.digits())));
        event.register(WastelinePayloads.GasZonesSync.TYPE, (payload, context) -> GasClient.setZones(payload.zones()));
    }
}
