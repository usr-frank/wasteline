package com.wasteline.navigation;

import com.wasteline.config.WastelineConfig;
import com.wasteline.registry.WastelineItems;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * A handheld radio. Use it to turn the dial: off, channel 1, 2, ... and off again. With Simple Voice
 * Chat installed, speaking with a radio in hand is heard by every radio on the same channel in range
 * (carried anywhere in the inventory). See compat.voicechat.
 */
public class RadioItem extends Item {
    public RadioItem(Properties properties) {
        super(properties);
    }

    public static int channel(ItemStack stack) {
        return stack.getOrDefault(WastelineItems.RADIO_CHANNEL.get(), 0);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack radio = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) {
            int next = NavRules.nextChannel(channel(radio), WastelineConfig.RADIO_CHANNELS.get());
            radio.set(WastelineItems.RADIO_CHANNEL.get(), next);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.LEVER_CLICK,
                    SoundSource.PLAYERS, 0.4f, next == 0 ? 0.6f : 1.4f);
            sp.sendSystemMessage(next == 0 ? Component.translatable("message.wasteline.radio_off")
                    : Component.translatable("message.wasteline.radio_channel", next), true);
        }
        return InteractionResult.SUCCESS;
    }
}
