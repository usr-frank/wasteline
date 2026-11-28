package com.wasteline.compat.voicechat;

import com.wasteline.WastelineMod;
import com.wasteline.navigation.NavigationEvents;

import de.maxhenkel.voicechat.api.ForgeVoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.MicrophonePacketEvent;
import de.maxhenkel.voicechat.api.packets.StaticSoundPacket;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * Simple Voice Chat plugin: radios. Speaking with a radio that is on in your hands also reaches every
 * survivor carrying a radio on the same channel within range, as a non-directional (static) sound,
 * on top of normal proximity voice. Simple Voice Chat finds this class by its annotation; it is never
 * loaded when the voice chat mod is absent.
 */
@ForgeVoicechatPlugin
public class WastelineVoicePlugin implements VoicechatPlugin {
    @Override
    public String getPluginId() {
        return WastelineMod.MOD_ID;
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        registration.registerEvent(MicrophonePacketEvent.class, WastelineVoicePlugin::onMicrophone);
    }

    private static void onMicrophone(MicrophonePacketEvent event) {
        VoicechatConnection senderConnection = event.getSenderConnection();
        if (senderConnection == null || !(senderConnection.getPlayer().getPlayer() instanceof ServerPlayer sender)) {
            return;
        }
        if (NavigationEvents.transmitChannel(sender) == 0) {
            return;
        }
        VoicechatServerApi api = event.getVoicechat();
        StaticSoundPacket packet = null;
        for (Player receiver : NavigationEvents.receivers(sender, sender.level().players())) {
            VoicechatConnection connection = api.getConnectionOf(receiver.getUUID());
            if (connection == null || connection.isDisabled()) {
                continue;
            }
            if (packet == null) {
                packet = event.getPacket().toStaticSoundPacket();
            }
            api.sendStaticSoundPacketTo(connection, packet);
        }
    }
}
