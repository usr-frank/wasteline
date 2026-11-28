package com.wasteline.navigation;

import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.wasteline.WastelineMod;
import com.wasteline.config.WastelineConfig;
import com.wasteline.registry.WastelineItems;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/** No coordinates for survivors, minimap instructions on login, and radio lookups. */
@EventBusSubscriber(modid = WastelineMod.MOD_ID)
public final class NavigationEvents {
    private NavigationEvents() {
    }

    @SubscribeEvent
    static void onServerStarted(ServerStartedEvent event) {
        applyCoordinateRules(event.getServer());
    }

    /** Hides F3 coordinates and the locator bar when the config asks for it. */
    public static void applyCoordinateRules(MinecraftServer server) {
        if (!WastelineConfig.HIDE_COORDINATES.get()) {
            return;
        }
        GameRules rules = server.overworld().getGameRules();
        rules.set(GameRules.REDUCED_DEBUG_INFO, true, server);
        rules.set(GameRules.LOCATOR_BAR, false, server);
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        for (String raw : WastelineConfig.LOGIN_MESSAGES.get()) {
            try {
                ComponentSerialization.CODEC.parse(player.registryAccess().createSerializationContext(JsonOps.INSTANCE),
                                JsonParser.parseString(raw))
                        .resultOrPartial(err -> WastelineMod.LOGGER.warn("Bad loginMessages entry {}: {}", raw, err))
                        .ifPresent(player::sendSystemMessage);
            } catch (RuntimeException e) {
                WastelineMod.LOGGER.warn("Bad loginMessages entry {}: {}", raw, e.getMessage());
            }
        }
    }

    /** Channel a player transmits on: a radio that is on, held in either hand (main hand first). 0 = none. */
    public static int transmitChannel(Player player) {
        int main = radioChannel(player.getMainHandItem());
        return main > 0 ? main : radioChannel(player.getOffhandItem());
    }

    /** Channels a player listens to: every radio that is on, anywhere in the inventory. */
    public static List<Integer> listenChannels(Player player) {
        List<Integer> out = new ArrayList<>();
        for (ItemStack s : player.getInventory()) {
            int c = radioChannel(s);
            if (c > 0 && !out.contains(c)) {
                out.add(c);
            }
        }
        return out;
    }

    /** Players that hear the sender over the radio (never the sender), from the candidates given. */
    public static List<Player> receivers(Player sender, List<? extends Player> candidates) {
        int channel = transmitChannel(sender);
        List<Player> out = new ArrayList<>();
        if (channel == 0) {
            return out;
        }
        double range = WastelineConfig.RADIO_RANGE.get();
        for (Player p : candidates) {
            if (p == sender || p.level() != sender.level() || !listenChannels(p).contains(channel)) {
                continue;
            }
            if (NavRules.hears(channel, channel, p.distanceToSqr(sender), range)) {
                out.add(p);
            }
        }
        return out;
    }

    private static int radioChannel(ItemStack s) {
        return s.is(WastelineItems.RADIO.get()) ? RadioItem.channel(s) : 0;
    }
}
