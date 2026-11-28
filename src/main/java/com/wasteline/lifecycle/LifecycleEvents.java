package com.wasteline.lifecycle;

import java.util.Optional;

import com.wasteline.WastelineMod;
import com.wasteline.config.WastelineConfig;
import com.wasteline.registry.WastelineAttachments;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerRespawnPositionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerSetSpawnEvent;

/** Permadeath: everything drops, beds don't save you, and every new life starts on the coast. */
@EventBusSubscriber(modid = WastelineMod.MOD_ID)
public final class LifecycleEvents {
    private LifecycleEvents() {
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    static void onDeath(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        boolean keepInventory = player.level().getGameRules().get(GameRules.KEEP_INVENTORY);
        if (keepInventory && WastelineConfig.FORCE_DROP_ON_DEATH.get()) {
            player.getInventory().dropAll();
        }
    }

    /** Beds and respawn anchors no longer set spawn. Commands (/spawnpoint) are "forced" and still work. */
    @SubscribeEvent
    static void onSetSpawn(PlayerSetSpawnEvent event) {
        if (WastelineConfig.DISABLE_BED_SPAWN.get() && event.getNewSpawn() != null && !event.isForced()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onRespawnPosition(PlayerRespawnPositionEvent event) {
        if (event.isFromEndFight() || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ServerLevel overworld = player.level().getServer().overworld();
        CoastalSpawn.find(overworld, player.getRandom()).ifPresent(pos ->
                event.setTeleportTransition(transitionTo(overworld, pos, player)));
    }

    /** A brand-new survivor (never initialised) also starts on the coast. */
    @SubscribeEvent(priority = EventPriority.LOW)
    static void onFirstLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isAlive()
                || player.isCreative() || player.isSpectator()
                || player.getData(WastelineAttachments.BODY).isInitialized()) {
            return;
        }
        ServerLevel overworld = player.level().getServer().overworld();
        Optional<Vec3> spot = CoastalSpawn.find(overworld, player.getRandom());
        spot.ifPresent(pos -> player.teleport(transitionTo(overworld, pos, player)));
    }

    private static TeleportTransition transitionTo(ServerLevel level, Vec3 pos, ServerPlayer player) {
        return new TeleportTransition(level, pos, Vec3.ZERO, player.getRandom().nextFloat() * 360f, 0f,
                TeleportTransition.DO_NOTHING);
    }
}
