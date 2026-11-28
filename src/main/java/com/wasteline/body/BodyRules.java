package com.wasteline.body;

import com.wasteline.WastelineMod;
import com.wasteline.registry.WastelineAttachments;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * The body rules, one server tick at a time. Pure game logic with no event
 * plumbing, so GameTests can drive it directly with known {@link BodyParams}.
 */
public final class BodyRules {
    public static final float TICK_SECONDS = 1f / 20f;

    public static final ResourceKey<DamageType> BLOOD_LOSS =
            ResourceKey.create(Registries.DAMAGE_TYPE, WastelineMod.id("blood_loss"));

    private static final AttributeModifier KNOCKED_OUT_SPEED =
            new AttributeModifier(WastelineMod.id("unconscious"), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    private static final AttributeModifier KNOCKED_OUT_JUMP =
            new AttributeModifier(WastelineMod.id("unconscious"), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

    private BodyRules() {
    }

    /** Sets a brand-new survivor's stats. */
    public static void initFresh(BodyState s, BodyParams p) {
        s.setBlood(p.maxBlood());
        s.setShock(0f);
        s.setEnergy(p.startEnergy());
        s.setWater(p.startWater());
        s.setStomach(0f);
        s.setStamina(p.maxStamina());
        s.setUnconsciousTicks(0);
        s.setLoad(p.maxStamina(), 0f);
        s.markInitialized();
    }

    /** One server tick of metabolism, regeneration, shock and death checks. */
    public static void tick(ServerPlayer player, BodyState s, BodyParams p) {
        if (!s.isInitialized()) {
            initFresh(s, p);
        }

        // Energy, water and digestion.
        float drainMul = player.isSprinting() ? p.sprintDrainMultiplier() : 1f;
        s.setEnergy(Math.min(p.maxEnergy(), s.energy() - p.energyDrain() * drainMul * TICK_SECONDS));
        s.setWater(Math.min(p.maxWater(), s.water() - p.waterDrain() * drainMul * TICK_SECONDS));
        s.setStomach(s.stomach() - p.digestion() * TICK_SECONDS);

        // Blood regeneration.
        if (s.energy() >= p.bloodRegenMinStat() && s.water() >= p.bloodRegenMinStat()) {
            s.setBlood(Math.min(p.maxBlood(), s.blood() + p.bloodRegen() * TICK_SECONDS));
        }

        // Health: regenerates only when well fed and watered; starvation hurts.
        if (s.energy() >= p.healthRegenMinStat() && s.water() >= p.healthRegenMinStat() && player.isHurt()) {
            player.heal(p.healthRegen() * TICK_SECONDS);
        }
        if (s.energy() <= 0f || s.water() <= 0f) {
            float damage = s.accumulateStarvation(p.starvationDamage() * TICK_SECONDS);
            if (damage > 0f) {
                player.hurtServer(player.level(), player.damageSources().starve(), damage);
            }
        }

        tickShock(player, s, p);
        StaminaRules.tick(player, s, p);

        // Bleeding out.
        if (s.blood() < p.bloodDeathThreshold() && player.isAlive()) {
            player.hurtServer(player.level(), player.damageSources().source(BLOOD_LOSS), Float.MAX_VALUE);
        }

        if (s.syncDue(p.syncIntervalTicks())) {
            s.updateRates(player.getHealth(), p.syncIntervalTicks() * TICK_SECONDS);
            player.syncData(WastelineAttachments.BODY);
        }
    }

    /** Applies the body effects of damage the survivor just took. */
    public static void onDamaged(ServerPlayer player, BodyState s, BodyParams p, float damage) {
        if (!s.isInitialized() || damage <= 0f) {
            return;
        }
        s.setBlood(s.blood() - damage * p.bloodPerDamage());
        s.setShock(Math.min(100f, s.shock() + damage * p.shockPerDamage()));
        if (!s.isUnconscious() && s.shock() >= p.shockKnockout()) {
            knockOut(player, s, p);
        }
    }

    private static void tickShock(ServerPlayer player, BodyState s, BodyParams p) {
        if (s.isUnconscious()) {
            s.setShock(s.shock() - p.shockRecoveryUnconscious() * TICK_SECONDS);
            s.setUnconsciousTicks(s.unconsciousTicks() - 1);
            int elapsed = p.unconsciousMaxTicks() - s.unconsciousTicks();
            if (s.unconsciousTicks() <= 0 || (elapsed >= p.unconsciousMinTicks() && s.shock() <= p.shockWake())) {
                wakeUp(player, s);
            }
        } else {
            s.setShock(s.shock() - p.shockRecovery() * TICK_SECONDS);
            if (s.shock() >= p.shockKnockout()) {
                knockOut(player, s, p);
            }
        }
    }

    public static void knockOut(ServerPlayer player, BodyState s, BodyParams p) {
        s.setUnconsciousTicks(Math.max(1, p.unconsciousMaxTicks()));
        player.setSprinting(false);
        setKnockedOutModifiers(player, true);
        player.syncData(WastelineAttachments.BODY);
    }

    public static void wakeUp(ServerPlayer player, BodyState s) {
        s.setUnconsciousTicks(0);
        setKnockedOutModifiers(player, false);
        player.syncData(WastelineAttachments.BODY);
    }

    /** Freezes movement and jumping while unconscious. Transient: re-applied on login if still knocked out. */
    public static void setKnockedOutModifiers(ServerPlayer player, boolean knockedOut) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        AttributeInstance jump = player.getAttribute(Attributes.JUMP_STRENGTH);
        if (knockedOut) {
            if (speed != null) speed.addOrUpdateTransientModifier(KNOCKED_OUT_SPEED);
            if (jump != null) jump.addOrUpdateTransientModifier(KNOCKED_OUT_JUMP);
        } else {
            if (speed != null) speed.removeModifier(KNOCKED_OUT_SPEED.id());
            if (jump != null) jump.removeModifier(KNOCKED_OUT_JUMP.id());
        }
    }
}
