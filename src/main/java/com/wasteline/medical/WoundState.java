package com.wasteline.medical;

import java.util.ArrayList;
import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * Wounds on a survivor. Each wound drains blood over time until bandaged.
 * Lives on the player as a data attachment, synced only to the owner.
 */
public final class WoundState {
    public enum Location { HEAD, TORSO, LEFT_ARM, RIGHT_ARM, LEFT_LEG, RIGHT_LEG }

    /**
     * A single wound with location, severity (0–100%) and infection stage.
     * Each tick, an infected wound drains blood; bandaging stops the drain.
     */
    public record Wound(Location location, float severity, int infectionTicks, boolean bandaged) {
        public static final MapCodec<Wound> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.STRING.xmap(s -> Location.valueOf(s), Location::name).fieldOf("location").forGetter(Wound::location),
                Codec.FLOAT.fieldOf("severity").forGetter(Wound::severity),
                Codec.INT.fieldOf("infection_ticks").forGetter(Wound::infectionTicks),
                Codec.BOOL.fieldOf("bandaged").forGetter(Wound::bandaged)
        ).apply(i, Wound::new));
        
        public static com.mojang.serialization.Codec<Wound> codec() {
            return CODEC.codec();
        }

        public Wound withBandage() {
            return new Wound(location, severity, infectionTicks, true);
        }

        public Wound tick(float infectionRate) {
            if (bandaged) {
                return this;
            }
            int newInfectionTicks = infectionTicks + (int)(20 * infectionRate);
            return new Wound(location, severity, newInfectionTicks, bandaged);
        }

        public boolean isInfected() {
            return infectionTicks > 0;
        }

        public int infectionStage() {
            if (infectionTicks < 1200) return 0; // < 1 minute
            if (infectionTicks < 3600) return 1; // < 3 minutes
            if (infectionTicks < 7200) return 2; // < 6 minutes
            return 3; // critical
        }
    }

    private List<Wound> wounds = new ArrayList<>();

    public WoundState() {
    }

    private WoundState(List<Wound> wounds) {
        this.wounds = new ArrayList<>(wounds);
    }

    public static final MapCodec<WoundState> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Wound.CODEC.codec().listOf().fieldOf("wounds").forGetter(s -> s.wounds)
    ).apply(i, WoundState::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, WoundState> STREAM_CODEC = StreamCodec.of(
            (buf, s) -> {
                buf.writeVarInt(s.wounds.size());
                for (Wound w : s.wounds) {
                    buf.writeUtf(w.location().name());
                    buf.writeFloat(w.severity());
                    buf.writeVarInt(w.infectionTicks());
                    buf.writeBoolean(w.bandaged());
                }
            },
            buf -> {
                WoundState s = new WoundState();
                int count = buf.readVarInt();
                for (int i = 0; i < count; i++) {
                    Location loc = Location.valueOf(buf.readUtf());
                    float severity = buf.readFloat();
                    int infection = buf.readVarInt();
                    boolean bandaged = buf.readBoolean();
                    s.wounds.add(new Wound(loc, severity, infection, bandaged));
                }
                return s;
            }
    );

    public List<Wound> wounds() {
        return new ArrayList<>(wounds);
    }

    public void addWound(Location location, float severity) {
        wounds.add(new Wound(location, Math.clamp(severity, 0f, 100f), 0, false));
    }

    public void bandageWound(int index) {
        if (index >= 0 && index < wounds.size()) {
            wounds.set(index, wounds.get(index).withBandage());
        }
    }

    public void tickWounds(float infectionRate) {
        for (int i = 0; i < wounds.size(); i++) {
            wounds.set(i, wounds.get(i).tick(infectionRate));
        }
        wounds.removeIf(w -> w.severity() <= 0);
    }

    public float totalBloodDrainPerSecond(float bloodDrainPerWound, float infectionMultiplier) {
        float drain = 0f;
        for (Wound w : wounds) {
            if (!w.bandaged()) {
                float stageDrain = w.isInfected() ? infectionMultiplier : 1f;
                drain += bloodDrainPerWound * (w.severity() / 100f) * stageDrain;
            }
        }
        return drain;
    }

    public int countWoundsWithStage(int stage) {
        int count = 0;
        for (Wound w : wounds) {
            if (w.infectionStage() == stage) {
                count++;
            }
        }
        return count;
    }
}
