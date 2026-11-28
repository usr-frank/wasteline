package com.wasteline.medical;

import com.wasteline.WastelineMod;
import com.wasteline.body.BodyEvents;
import com.wasteline.body.BodyState;
import com.wasteline.registry.WastelineAttachments;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Wires medical rules into game events. Runs server-side only.
 */
@EventBusSubscriber(modid = WastelineMod.MOD_ID)
public final class MedicalEvents {
    private MedicalEvents() {
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!player.isAlive() || player.isCreative() || player.isSpectator()) {
            return;
        }

        WoundState wounds = player.getData(WastelineAttachments.WOUNDS);
        DiseaseState diseases = player.getData(WastelineAttachments.DISEASES);
        DiseaseRegistry registry = DiseaseRegistry.get(player.level());

        MedicalRules.tickWounds(wounds);
        MedicalRules.tickDiseases(diseases, registry);

        BodyState body = player.getData(WastelineAttachments.BODY);
        body.setBlood(body.blood() - MedicalRules.woundBleedingPerTick(wounds));
        player.syncData(WastelineAttachments.BODY);
        player.syncData(WastelineAttachments.WOUNDS);
        player.syncData(WastelineAttachments.DISEASES);
    }

    @SubscribeEvent
    static void onFall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!player.isAlive() || player.isCreative() || player.isSpectator()) {
            return;
        }

        float distance = (float) event.getDistance();
        if (distance > 2.5f) {
            WoundState wounds = player.getData(WastelineAttachments.WOUNDS);
            float severity = Math.min(100f, distance * 5f);

            WoundState.Location loc = randomLegOrTorso();
            wounds.addWound(loc, severity);

            if (distance > 4f) {
                wounds.addWound(randomLegOrTorso(), Math.min(100f, (distance - 4f) * 3f));
            }

            player.syncData(WastelineAttachments.WOUNDS);
        }
    }

    private static WoundState.Location randomLegOrTorso() {
        return switch (Math.random() > 0.5 ? 0 : 1) {
            case 0 -> Math.random() > 0.5 ? WoundState.Location.LEFT_LEG : WoundState.Location.RIGHT_LEG;
            default -> WoundState.Location.TORSO;
        };
    }
}
