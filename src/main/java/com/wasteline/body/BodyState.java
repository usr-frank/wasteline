package com.wasteline.body;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * Hidden body stats of one survivor. Lives on the player as a data attachment,
 * is saved with the player, synced only to its owner, and never copied on
 * death: death means a fresh survivor.
 *
 * <p>Health is vanilla health (see docs/DECISIONS.md); everything else is here.
 * All limits and rates come from {@link com.wasteline.config.WastelineConfig}.
 */
public final class BodyState {
    /** Sentinel: a brand-new survivor whose stats are set from config on first tick. */
    private boolean initialized;

    private float blood;
    private float shock;
    private float energy;
    private float water;
    /** Stomach contents in millilitres. */
    private float stomach;
    private float stamina;
    /** Ticks remaining unconscious; 0 = awake. */
    private int unconsciousTicks;

    // Rates per second, computed server-side once per sync for the HUD trend arrows. Not saved.
    private float bloodRate;
    private float healthRate;
    private float energyRate;
    private float waterRate;
    /** Current max stamina (after the weight penalty), synced for the HUD. Not saved. */
    private float maxStamina = 100f;
    /** Current carried weight in kilograms, synced for the HUD. Not saved. */
    private float carriedKg;

    // Server-only bookkeeping. Neither saved nor synced.
    private int ticksSinceSync;
    private float prevBlood = Float.NaN;
    private float prevHealth;
    private float prevEnergy;
    private float prevWater;
    private float pendingStarvation;
    /** True after stamina hits 0, until it recovers to the resume threshold. */
    private boolean exhausted;

    public BodyState() {
    }

    private BodyState(boolean initialized, float blood, float shock, float energy, float water,
                      float stomach, float stamina, int unconsciousTicks) {
        this.initialized = initialized;
        this.blood = blood;
        this.shock = shock;
        this.energy = energy;
        this.water = water;
        this.stomach = stomach;
        this.stamina = stamina;
        this.unconsciousTicks = unconsciousTicks;
    }

    public static final MapCodec<BodyState> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.BOOL.optionalFieldOf("initialized", false).forGetter(s -> s.initialized),
            Codec.FLOAT.optionalFieldOf("blood", 0f).forGetter(s -> s.blood),
            Codec.FLOAT.optionalFieldOf("shock", 0f).forGetter(s -> s.shock),
            Codec.FLOAT.optionalFieldOf("energy", 0f).forGetter(s -> s.energy),
            Codec.FLOAT.optionalFieldOf("water", 0f).forGetter(s -> s.water),
            Codec.FLOAT.optionalFieldOf("stomach", 0f).forGetter(s -> s.stomach),
            Codec.FLOAT.optionalFieldOf("stamina", 0f).forGetter(s -> s.stamina),
            Codec.INT.optionalFieldOf("unconscious_ticks", 0).forGetter(s -> s.unconsciousTicks)
    ).apply(i, BodyState::new));

    /** Owner-only network format: current values plus HUD-only rates. */
    public static final StreamCodec<RegistryFriendlyByteBuf, BodyState> STREAM_CODEC = StreamCodec.of(
            (buf, s) -> {
                buf.writeBoolean(s.initialized);
                buf.writeFloat(s.blood);
                buf.writeFloat(s.shock);
                buf.writeFloat(s.energy);
                buf.writeFloat(s.water);
                buf.writeFloat(s.stomach);
                buf.writeFloat(s.stamina);
                buf.writeVarInt(s.unconsciousTicks);
                buf.writeFloat(s.bloodRate);
                buf.writeFloat(s.healthRate);
                buf.writeFloat(s.energyRate);
                buf.writeFloat(s.waterRate);
                buf.writeFloat(s.maxStamina);
                buf.writeFloat(s.carriedKg);
                buf.writeBoolean(s.exhausted);
            },
            buf -> {
                BodyState s = new BodyState(buf.readBoolean(), buf.readFloat(), buf.readFloat(), buf.readFloat(),
                        buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readVarInt());
                s.bloodRate = buf.readFloat();
                s.healthRate = buf.readFloat();
                s.energyRate = buf.readFloat();
                s.waterRate = buf.readFloat();
                s.maxStamina = buf.readFloat();
                s.carriedKg = buf.readFloat();
                s.exhausted = buf.readBoolean();
                return s;
            });

    public boolean isInitialized() { return initialized; }
    public void markInitialized() { this.initialized = true; }

    public float blood() { return blood; }
    public float shock() { return shock; }
    public float energy() { return energy; }
    public float water() { return water; }
    public float stomach() { return stomach; }
    public float stamina() { return stamina; }
    public int unconsciousTicks() { return unconsciousTicks; }
    public boolean isUnconscious() { return unconsciousTicks > 0; }

    public float bloodRate() { return bloodRate; }
    public float healthRate() { return healthRate; }
    public float energyRate() { return energyRate; }
    public float waterRate() { return waterRate; }
    public float maxStamina() { return maxStamina; }
    public float carriedKg() { return carriedKg; }

    public void setBlood(float v) { this.blood = Math.max(0f, v); }
    public void setShock(float v) { this.shock = Math.max(0f, v); }
    public void setEnergy(float v) { this.energy = Math.max(0f, v); }
    public void setWater(float v) { this.water = Math.max(0f, v); }
    public void setStomach(float v) { this.stomach = Math.max(0f, v); }
    public void setStamina(float v) { this.stamina = Math.max(0f, v); }
    public void setUnconsciousTicks(int v) { this.unconsciousTicks = Math.max(0, v); }

    public void setRates(float blood, float health, float energy, float water) {
        this.bloodRate = blood;
        this.healthRate = health;
        this.energyRate = energy;
        this.waterRate = water;
    }

    public void setLoad(float maxStamina, float carriedKg) {
        this.maxStamina = maxStamina;
        this.carriedKg = carriedKg;
    }

    /** Counts a tick; returns true (and resets) when {@code interval} ticks have passed. */
    boolean syncDue(int interval) {
        if (++ticksSinceSync >= interval) {
            ticksSinceSync = 0;
            return true;
        }
        return false;
    }

    /** Updates the HUD trend rates from the change since the previous call. */
    void updateRates(float health, float seconds) {
        if (!Float.isNaN(prevBlood) && seconds > 0) {
            setRates((blood - prevBlood) / seconds, (health - prevHealth) / seconds,
                    (energy - prevEnergy) / seconds, (water - prevWater) / seconds);
        }
        prevBlood = blood;
        prevHealth = health;
        prevEnergy = energy;
        prevWater = water;
    }

    /** Adds starvation damage; returns the whole points of damage ready to apply now. */
    float accumulateStarvation(float amount) {
        pendingStarvation += amount;
        if (pendingStarvation >= 1f) {
            float whole = (float) Math.floor(pendingStarvation);
            pendingStarvation -= whole;
            return whole;
        }
        return 0f;
    }

    public boolean isExhausted() { return exhausted; }
    void setExhausted(boolean exhausted) { this.exhausted = exhausted; }
}
