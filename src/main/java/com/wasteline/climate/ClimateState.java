package com.wasteline.climate;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * Body heat and skin wetness. Heat runs from -1 (freezing) to 1 (overheating);
 * 0 is comfortable. A player attachment: saved, owner-synced once a second, not
 * copied on death.
 */
public final class ClimateState {
    private float heat;
    private float skinWetness;

    // Synced for the HUD, not saved.
    private float feltTemp = 18f;
    private float heatRate;

    // Server only.
    private float pendingFreezeDamage;
    private float fireNearness;

    public ClimateState() {
    }

    private ClimateState(float heat, float skinWetness) {
        this.heat = heat;
        this.skinWetness = skinWetness;
    }

    public static final MapCodec<ClimateState> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.FLOAT.optionalFieldOf("heat", 0f).forGetter(s -> s.heat),
            Codec.FLOAT.optionalFieldOf("skin_wetness", 0f).forGetter(s -> s.skinWetness)
    ).apply(i, ClimateState::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, ClimateState> STREAM_CODEC = StreamCodec.of(
            (buf, s) -> {
                buf.writeFloat(s.heat);
                buf.writeFloat(s.skinWetness);
                buf.writeFloat(s.feltTemp);
                buf.writeFloat(s.heatRate);
            },
            buf -> {
                ClimateState s = new ClimateState(buf.readFloat(), buf.readFloat());
                s.feltTemp = buf.readFloat();
                s.heatRate = buf.readFloat();
                return s;
            });

    public float heat() { return heat; }
    public float skinWetness() { return skinWetness; }
    public float feltTemp() { return feltTemp; }
    public float heatRate() { return heatRate; }

    public void setHeat(float v) { heat = Math.clamp(v, -1f, 1f); }
    public void setSkinWetness(float v) { skinWetness = Math.clamp(v, 0f, 1f); }
    void setFeltTemp(float v) { feltTemp = v; }
    void setHeatRate(float v) { heatRate = v; }
    float fireNearness() { return fireNearness; }
    void setFireNearness(float v) { fireNearness = v; }

    float accumulateFreeze(float amount) {
        pendingFreezeDamage += amount;
        if (pendingFreezeDamage >= 1f) {
            float whole = (float) Math.floor(pendingFreezeDamage);
            pendingFreezeDamage -= whole;
            return whole;
        }
        return 0f;
    }
}
