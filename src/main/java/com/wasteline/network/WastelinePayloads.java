package com.wasteline.network;

import com.wasteline.WastelineMod;
import com.wasteline.food.FoodEvents;
import com.wasteline.gear.Backpacks;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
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

    /** Server to client: open the lock screen for a gate (set a new code, or enter one). */
    public record OpenLockScreen(BlockPos pos, boolean set, int digits) implements CustomPacketPayload {
        public static final Type<OpenLockScreen> TYPE = new Type<>(WastelineMod.id("open_lock_screen"));
        public static final StreamCodec<ByteBuf, OpenLockScreen> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, OpenLockScreen::pos, ByteBufCodecs.BOOL, OpenLockScreen::set,
                ByteBufCodecs.VAR_INT, OpenLockScreen::digits, OpenLockScreen::new);
        @Override public Type<OpenLockScreen> type() { return TYPE; }
    }

    /** Client to server: a code typed into the lock screen. The server re-checks everything. */
    public record LockCode(BlockPos pos, String code, boolean set, boolean remove) implements CustomPacketPayload {
        public static final Type<LockCode> TYPE = new Type<>(WastelineMod.id("lock_code"));
        public static final StreamCodec<ByteBuf, LockCode> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, LockCode::pos, ByteBufCodecs.stringUtf8(8), LockCode::code,
                ByteBufCodecs.BOOL, LockCode::set, ByteBufCodecs.BOOL, LockCode::remove, LockCode::new);
        @Override public Type<LockCode> type() { return TYPE; }
    }

    /** Server to client: the gas zones that are warning or active, for fog, flares and the HUD. */
    public record GasZonesSync(java.util.List<com.wasteline.hazard.GasRules.Zone> zones) implements CustomPacketPayload {
        public static final Type<GasZonesSync> TYPE = new Type<>(WastelineMod.id("gas_zones"));
        public static final StreamCodec<ByteBuf, GasZonesSync> STREAM_CODEC = ByteBufCodecs
                .fromCodec(com.wasteline.hazard.GasRules.Zone.CODEC.listOf()).map(GasZonesSync::new, GasZonesSync::zones);
        @Override public Type<GasZonesSync> type() { return TYPE; }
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
        registrar.playToServer(LockCode.TYPE, LockCode.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                com.wasteline.base.BaseEvents.onLockCode(player, payload);
            }
        });
        // Handled on the client (see client.ClientPayloads), so the server never loads screen classes.
        registrar.playToClient(OpenLockScreen.TYPE, OpenLockScreen.STREAM_CODEC);
        registrar.playToClient(GasZonesSync.TYPE, GasZonesSync.STREAM_CODEC);
    }
}
