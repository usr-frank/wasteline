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
 * The body rules, one server tick at a time. {@link #metabolize} is pure logic
 * on a {@link BodyState} (GameTests drive it directly with known
 * {@link BodyParams}); {@link #tick} applies its outcome to a real player.
 */
public final class BodyRules {
    public static final float TICK_SECONDS = 1f / 20f;

    public static final ResourceKey<DamageType> BLOOD_LOSS =
            ResourceKey.create(Registries.DAMAGE_TYPE, WastelineMod.id("blood_loss"));

    private static final AttributeModifier KNOCKED_OUT_SPEED =
            new AttributeModifier(WastelineMod.id("unconscious"), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    private static final AttributeModifier KNOCKED_OUT_JUMP =
            new AttributeModifier(WastelineMod.id("unconscious"), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

    public enum ShockChange { NONE, KNOCKED_OUT, WOKE_UP }

    /** What one tick of metabolism wants done to the player. */
    public record Outcome(float heal, float starvationDamage, boolean bledOut, ShockChange shock) {
    }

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

    /**
     * One tick of energy/water drain, digestion, blood regeneration, health
     * regeneration, starvation and shock. Changes only {@code s}.
     *
     * @param sprinting whether the survivor sprinted this tick
     * @param hurt      whether vanilla health is below maximum
     */
    public static Outcome metabolize(BodyState s, BodyParams p, boolean sprinting, boolean hurt) {
        if (!s.isInitialized()) {
            initFresh(s, p);
        }

        float drainMul = sprinting ? p.sprintDrainMultiplier() : 1f;
        s.setEnergy(Math.min(p.maxEnergy(), s.energy() - p.energyDrain() * drainMul * TICK_SECONDS));
        s.setWater(Math.min(p.maxWater(), s.water() - p.waterDrain() * drainMul * TICK_SECONDS));
        s.setStomach(s.stomach() - p.digestion() * TICK_SECONDS);

        if (s.energy() >= p.bloodRegenMinStat() && s.water() >= p.bloodRegenMinStat()) {
            s.setBlood(Math.min(p.maxBlood(), s.blood() + p.bloodRegen() * TICK_SECONDS));
        }

        float heal = 0f;
        if (hurt && s.energy() >= p.healthRegenMinStat() && s.water() >= p.healthRegenMinStat()) {
            heal = p.healthRegen() * TICK_SECONDS;
        }
        float starvation = 0f;
        if (s.energy() <= 0f || s.water() <= 0f) {
            starvation = s.accumulateStarvation(p.starvationDamage() * TICK_SECONDS);
        }

        ShockChange shock = tickShock(s, p);
        return new Outcome(heal, starvation, s.blood() < p.bloodDeathThreshold(), shock);
    }

    /** One server tick for a real survivor: metabolism, stamina, then applying the outcome. */
    public static void tick(ServerPlayer player, BodyState s, BodyParams p) {
        Outcome o = metabolize(s, p, player.isSprinting(), player.isHurt());
        StaminaRules.tick(player, s, p);

        if (o.heal() > 0f) {
            player.heal(o.heal());
        }
        if (o.starvationDamage() > 0f) {
            player.hurtServer(player.level(), player.damageSources().starve(), o.starvationDamage());
        }
        if (o.shock() == ShockChange.KNOCKED_OUT) {
            applyKnockOut(player);
        } else if (o.shock() == ShockChange.WOKE_UP) {
            setKnockedOutModifiers(player, false);
            player.syncData(WastelineAttachments.BODY);
        }
        if (o.bledOut() && player.isAlive()) {
            player.hurtServer(player.level(), player.damageSources().source(BLOOD_LOSS), Float.MAX_VALUE);
        }

        if (s.syncDue(p.syncIntervalTicks())) {
            s.updateRates(player.getHealth(), p.syncIntervalTicks() * TICK_SECONDS);
            player.syncData(WastelineAttachments.BODY);
        }
    }

    /** Body effects of damage just taken. Returns true if it knocked the survivor out. Pure. */
    public static boolean applyDamage(BodyState s, BodyParams p, float damage) {
        if (!s.isInitialized() || damage <= 0f) {
            return false;
        }
        s.setBlood(s.blood() - damage * p.bloodPerDamage());
        s.setShock(Math.min(100f, s.shock() + damage * p.shockPerDamage()));
        if (!s.isUnconscious() && s.shock() >= p.shockKnockout()) {
            s.setUnconsciousTicks(Math.max(1, p.unconsciousMaxTicks()));
            return true;
        }
        return false;
    }

    public static void onDamaged(ServerPlayer player, BodyState s, BodyParams p, float damage) {
        if (applyDamage(s, p, damage)) {
            applyKnockOut(player);
        }
    }

    private static ShockChange tickShock(BodyState s, BodyParams p) {
        if (s.isUnconscious()) {
            s.setShock(s.shock() - p.shockRecoveryUnconscious() * TICK_SECONDS);
            s.setUnconsciousTicks(s.unconsciousTicks() - 1);
            int elapsed = p.unconsciousMaxTicks() - s.unconsciousTicks();
            if (s.unconsciousTicks() <= 0 || (elapsed >= p.unconsciousMinTicks() && s.shock() <= p.shockWake())) {
                s.setUnconsciousTicks(0);
                return ShockChange.WOKE_UP;
            }
            return ShockChange.NONE;
        }
        s.setShock(s.shock() - p.shockRecovery() * TICK_SECONDS);
        if (s.shock() >= p.shockKnockout()) {
            s.setUnconsciousTicks(Math.max(1, p.unconsciousMaxTicks()));
            return ShockChange.KNOCKED_OUT;
        }
        return ShockChange.NONE;
    }

    private static void applyKnockOut(ServerPlayer player) {
        player.setSprinting(false);
        setKnockedOutModifiers(player, true);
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
