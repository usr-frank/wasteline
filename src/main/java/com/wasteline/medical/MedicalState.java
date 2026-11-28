package com.wasteline.medical;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;

/**
 * A survivor's medical condition: blood type, wounds, a broken leg, active
 * medication and diseases. A player attachment: saved, synced to the owner
 * only (at most once a second, or right after a change), never copied on death.
 */
public final class MedicalState {

    public enum Dressing implements StringRepresentable {
        NONE, RAG, BANDAGE;
        public static final Codec<Dressing> CODEC = StringRepresentable.fromEnum(Dressing::values);
        @Override public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    public enum Fracture implements StringRepresentable {
        NONE, BROKEN, SPLINTED;
        public static final Codec<Fracture> CODEC = StringRepresentable.fromEnum(Fracture::values);
        @Override public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    /** An open wound. Bleeds until dressed; a dressed wound closes after the configured time. */
    public record Wound(int ageTicks, Dressing dressing, boolean disinfected) {
        public static final Codec<Wound> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("age").forGetter(Wound::ageTicks),
                Dressing.CODEC.optionalFieldOf("dressing", Dressing.NONE).forGetter(Wound::dressing),
                Codec.BOOL.optionalFieldOf("disinfected", false).forGetter(Wound::disinfected)
        ).apply(i, Wound::new));

        public boolean bleeding() { return dressing == Dressing.NONE; }
    }

    /** A disease in progress. {@code recoveryTicks} builds up while a curing medication is active. */
    public record ActiveDisease(Identifier id, int stage, int stageTicks, int recoveryTicks) {
        public static final Codec<ActiveDisease> CODEC = RecordCodecBuilder.create(i -> i.group(
                Identifier.CODEC.fieldOf("id").forGetter(ActiveDisease::id),
                Codec.INT.optionalFieldOf("stage", 0).forGetter(ActiveDisease::stage),
                Codec.INT.optionalFieldOf("stage_ticks", 0).forGetter(ActiveDisease::stageTicks),
                Codec.INT.optionalFieldOf("recovery_ticks", 0).forGetter(ActiveDisease::recoveryTicks)
        ).apply(i, ActiveDisease::new));
    }

    private Optional<BloodType> bloodType = Optional.empty();
    private boolean bloodTypeKnown;
    private final List<Wound> wounds = new ArrayList<>();
    private Fracture fracture = Fracture.NONE;
    private int fractureTicks;
    private final Map<Identifier, Integer> medications = new HashMap<>();
    private final List<ActiveDisease> diseases = new ArrayList<>();
    private int painkillerTicks;

    // Server-only bookkeeping: neither saved nor synced.
    private boolean dirty = true;
    private int ticksSinceSync;
    private float pendingSicknessDamage;

    public MedicalState() {
    }

    private MedicalState(Optional<BloodType> bloodType, boolean known, List<Wound> wounds, Fracture fracture,
                         int fractureTicks, Map<Identifier, Integer> medications, List<ActiveDisease> diseases,
                         int painkillerTicks) {
        this.bloodType = bloodType;
        this.bloodTypeKnown = known;
        this.wounds.addAll(wounds);
        this.fracture = fracture;
        this.fractureTicks = fractureTicks;
        this.medications.putAll(medications);
        this.diseases.addAll(diseases);
        this.painkillerTicks = painkillerTicks;
    }

    public static final MapCodec<MedicalState> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            BloodType.CODEC.optionalFieldOf("blood_type").forGetter(s -> s.bloodType),
            Codec.BOOL.optionalFieldOf("blood_type_known", false).forGetter(s -> s.bloodTypeKnown),
            Wound.CODEC.listOf().optionalFieldOf("wounds", List.of()).forGetter(s -> s.wounds),
            Fracture.CODEC.optionalFieldOf("fracture", Fracture.NONE).forGetter(s -> s.fracture),
            Codec.INT.optionalFieldOf("fracture_ticks", 0).forGetter(s -> s.fractureTicks),
            Codec.unboundedMap(Identifier.CODEC, Codec.INT).optionalFieldOf("medications", Map.of()).forGetter(s -> s.medications),
            ActiveDisease.CODEC.listOf().optionalFieldOf("diseases", List.of()).forGetter(s -> s.diseases),
            Codec.INT.optionalFieldOf("painkiller_ticks", 0).forGetter(s -> s.painkillerTicks)
    ).apply(i, MedicalState::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, MedicalState> STREAM_CODEC =
            ByteBufCodecs.fromCodecWithRegistries(CODEC.codec());

    // ------------------------------------------------------------- reads

    public Optional<BloodType> bloodType() { return bloodType; }
    public boolean bloodTypeKnown() { return bloodTypeKnown; }
    public List<Wound> wounds() { return List.copyOf(wounds); }
    public int bleedingWounds() { return (int) wounds.stream().filter(Wound::bleeding).count(); }
    public Fracture fracture() { return fracture; }
    public int fractureTicks() { return fractureTicks; }
    public Map<Identifier, Integer> medications() { return Map.copyOf(medications); }
    public boolean onMedication(Identifier id) { return medications.getOrDefault(id, 0) > 0; }
    public List<ActiveDisease> diseases() { return List.copyOf(diseases); }
    public boolean has(Identifier disease) { return diseases.stream().anyMatch(d -> d.id().equals(disease)); }
    public int painkillerTicks() { return painkillerTicks; }
    public boolean onPainkillers() { return painkillerTicks > 0; }

    // ------------------------------------------------------------ writes (all mark dirty)

    public void setBloodType(BloodType type) { bloodType = Optional.of(type); dirty = true; }
    public void setBloodTypeKnown(boolean known) { bloodTypeKnown = known; dirty = true; }

    public void setWounds(List<Wound> list) { wounds.clear(); wounds.addAll(list); dirty = true; }
    public void addWound() { wounds.add(new Wound(0, Dressing.NONE, false)); dirty = true; }

    public void setFracture(Fracture f, int ticks) { fracture = f; fractureTicks = ticks; dirty = true; }
    void tickFracture() { fractureTicks++; }

    public void setMedication(Identifier id, int ticks) {
        if (ticks > 0) medications.merge(id, ticks, Math::max); else medications.remove(id);
        dirty = true;
    }
    void tickMedications() { medications.replaceAll((k, v) -> v - 1); if (medications.values().removeIf(v -> v <= 0)) dirty = true; }

    public void setPainkillerTicks(int ticks) { painkillerTicks = Math.max(painkillerTicks, ticks); dirty = true; }
    void tickPainkiller() { if (painkillerTicks > 0 && --painkillerTicks == 0) dirty = true; }

    public void setDiseases(List<ActiveDisease> list) { diseases.clear(); diseases.addAll(list); dirty = true; }
    /** Counter updates that the client doesn't need right away (picked up by the periodic sync). */
    void setDiseasesQuietly(List<ActiveDisease> list) { diseases.clear(); diseases.addAll(list); }
    void setWoundsQuietly(List<Wound> list) { wounds.clear(); wounds.addAll(list); }
    /** Adds a disease at stage 0 unless already present. Returns true if newly caught. */
    public boolean catchDisease(Identifier id) {
        if (has(id)) return false;
        diseases.add(new ActiveDisease(id, 0, 0, 0));
        dirty = true;
        return true;
    }
    public void cure(Identifier id) { if (diseases.removeIf(d -> d.id().equals(id))) dirty = true; }

    void markDirty() { dirty = true; }

    /** Whole points of sickness damage ready to apply after adding {@code amount}. */
    float accumulateSickness(float amount) {
        pendingSicknessDamage += amount;
        if (pendingSicknessDamage >= 1f) {
            float whole = (float) Math.floor(pendingSicknessDamage);
            pendingSicknessDamage -= whole;
            return whole;
        }
        return 0f;
    }

    /** True when the owner should be sent an update now (changed, or the periodic refresh is due). */
    boolean takeSyncDue(int refreshTicks) {
        ticksSinceSync++;
        if (dirty || ticksSinceSync >= refreshTicks) {
            dirty = false;
            ticksSinceSync = 0;
            return true;
        }
        return false;
    }
}
