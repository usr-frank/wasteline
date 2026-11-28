package com.wasteline.network;

import com.wasteline.WastelineMod;
import com.wasteline.food.FoodEvents;
import com.wasteline.gear.Backpacks;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Client-to-server requests. They carry no data: the server decides everything
 * from its own view of the player (what they wear, what they look at).
 */
@EventBusSubscriber(modid = WastelineMod.MOD_ID)
public final class WastelinePayloads {

    /** "Open the backpack I'm wearing." */
    public record OpenBackpack() implements CustomPacketPayload {
        public static final Type<OpenBackpack> TYPE = new Type<>(WastelineMod.id("open_backpack"));
        public static final StreamCodec<ByteBuf, OpenBackpack> STREAM_CODEC = StreamCodec.unit(new OpenBackpack());
        @Override public Type<OpenBackpack> type() { return TYPE; }
    }

    /** "Drink from the water I'm looking at." */
    public record DrinkFromSource() implements CustomPacketPayload {
        public static final Type<DrinkFromSource> TYPE = new Type<>(WastelineMod.id("drink_from_source"));
        public static final StreamCodec<ByteBuf, DrinkFromSource> STREAM_CODEC = StreamCodec.unit(new DrinkFromSource());
        @Override public Type<DrinkFromSource> type() { return TYPE; }
    }

    private WastelinePayloads() {
    }

    @SubscribeEvent
    static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(OpenBackpack.TYPE, OpenBackpack.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                Backpacks.open(player);
            }
        });
        registrar.playToServer(DrinkFromSource.TYPE, DrinkFromSource.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                FoodEvents.drinkFromSource(player);
            }
        });
    }
}
