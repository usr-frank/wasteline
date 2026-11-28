package com.wasteline.gametest;

import java.util.List;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import com.wasteline.config.WastelineConfig;
import com.wasteline.navigation.NavRules;
import com.wasteline.navigation.NavigationEvents;
import com.wasteline.registry.WastelineItems;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;
import net.neoforged.neoforge.common.util.FakePlayer;

/** Phase 10 GameTests: compass bearings, hidden coordinates, the radio dial and who hears a radio. */
final class NavigationGameTests {
    private NavigationGameTests() {
    }

    static void registerAll() {
        WastelineGameTests.test("compass_bearings", NavigationGameTests::bearings);
        WastelineGameTests.test("coordinates_hidden_by_default", NavigationGameTests::coordinatesHidden);
        WastelineGameTests.test("radio_dial_cycles_channels", NavigationGameTests::dial);
        WastelineGameTests.test("radio_reaches_same_channel_in_range", NavigationGameTests::receivers);
    }

    private static void bearings(GameTestHelper h) {
        h.assertTrue(NavRules.bearing(180f) == 0 && NavRules.cardinal(0).equals("N"), "yaw 180 faces north");
        h.assertTrue(NavRules.bearing(-90f) == 90 && NavRules.cardinal(90).equals("E"), "yaw -90 faces east");
        h.assertTrue(NavRules.bearing(0f) == 180 && NavRules.cardinal(180).equals("S"), "yaw 0 faces south");
        h.assertTrue(NavRules.bearing(90f) == 270 && NavRules.cardinal(270).equals("W"), "yaw 90 faces west");
        h.assertTrue(NavRules.bearing(45f + 720f) == 225 && NavRules.cardinal(225).equals("SW"), "angles wrap");
        h.assertTrue(NavRules.cardinal(359).equals("N"), "359 degrees rounds to north");
        h.succeed();
    }

    private static void coordinatesHidden(GameTestHelper h) {
        NavigationEvents.applyCoordinateRules(h.getLevel().getServer());
        GameRules rules = h.getLevel().getServer().overworld().getGameRules();
        boolean hide = WastelineConfig.HIDE_COORDINATES.get();
        h.assertTrue(!hide || rules.get(GameRules.REDUCED_DEBUG_INFO), "F3 shows no coordinates");
        h.assertTrue(!hide || !rules.get(GameRules.LOCATOR_BAR), "no locator bar");
        h.succeed();
    }

    private static void dial(GameTestHelper h) {
        int channels = WastelineConfig.RADIO_CHANNELS.get();
        int c = 0;
        for (int i = 1; i <= channels; i++) {
            c = NavRules.nextChannel(c, channels);
            h.assertTrue(c == i, "the dial goes to channel " + i);
        }
        h.assertTrue(NavRules.nextChannel(c, channels) == 0, "after the last channel the radio turns off");
        h.succeed();
    }

    private static FakePlayer survivor(GameTestHelper h, String name, double x, int channel, boolean inHand) {
        FakePlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), name));
        p.setPos(x, 0, 0);
        if (channel >= 0) {
            ItemStack radio = new ItemStack(WastelineItems.RADIO.get());
            radio.set(WastelineItems.RADIO_CHANNEL.get(), channel);
            if (inHand) {
                p.setItemInHand(InteractionHand.MAIN_HAND, radio);
            } else {
                p.getInventory().add(radio);
            }
        }
        return p;
    }

    private static void receivers(GameTestHelper h) {
        double range = WastelineConfig.RADIO_RANGE.get();
        FakePlayer sender = survivor(h, "sender", 0, 3, true);
        FakePlayer friend = survivor(h, "friend", range * 0.5, 3, false);     // same channel, in the backpack
        FakePlayer other = survivor(h, "other", 10, 4, false);               // other channel
        FakePlayer far = survivor(h, "far", range + 50, 3, false);           // out of range
        FakePlayer deaf = survivor(h, "deaf", 5, -1, false);                 // no radio
        FakePlayer off = survivor(h, "off", 5, 0, false);                    // radio off
        List<FakePlayer> all = List.of(sender, friend, other, far, deaf, off);
        try {
            List<Player> heard = NavigationEvents.receivers(sender, all);
            h.assertTrue(heard.size() == 1 && heard.get(0) == friend,
                    "only the same channel in range hears (got " + heard.size() + ")");
            sender.getMainHandItem().set(WastelineItems.RADIO_CHANNEL.get(), 0);
            h.assertTrue(NavigationEvents.receivers(sender, all).isEmpty(), "a radio that is off sends nothing");
            ItemStack pocketed = sender.getMainHandItem().copy();
            pocketed.set(WastelineItems.RADIO_CHANNEL.get(), 3);
            sender.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            sender.getInventory().setItem(20, pocketed); // a backpack slot, not the hotbar
            h.assertTrue(NavigationEvents.transmitChannel(sender) == 0, "a radio must be in hand to talk");
            h.succeed();
        } finally {
            all.forEach(FakePlayer::discard);
        }
    }
}
