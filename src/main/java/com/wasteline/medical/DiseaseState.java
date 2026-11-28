package com.wasteline.medical;

import java.util.ArrayList;
import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/**
 * Active diseases on a survivor. Each disease has stages and symptoms.
 * Lives on the player as a data attachment, synced only to the owner.
 */
public final class DiseaseState {
    /**
     * One active disease with its stage and ticks in that stage.
     */
    public record ActiveDisease(Identifier id, int stage, int stageTicks) {
        public static final MapCodec<ActiveDisease> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Identifier.CODEC.fieldOf("id").forGetter(ActiveDisease::id),
                Codec.INT.fieldOf("stage").forGetter(ActiveDisease::stage),
                Codec.INT.fieldOf("stage_ticks").forGetter(ActiveDisease::stageTicks)
        ).apply(i, ActiveDisease::new));
        
        public static com.mojang.serialization.Codec<ActiveDisease> codec() {
            return CODEC.codec();
        }

        public ActiveDisease nextStage() {
            return new ActiveDisease(id, stage + 1, 0);
        }

        public ActiveDisease tick() {
            return new ActiveDisease(id, stage, stageTicks + 1);
        }
    }

    private List<ActiveDisease> diseases = new ArrayList<>();

    public DiseaseState() {
    }

    private DiseaseState(List<ActiveDisease> diseases) {
        this.diseases = new ArrayList<>(diseases);
    }

    public static final MapCodec<DiseaseState> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            ActiveDisease.CODEC.codec().listOf().fieldOf("diseases").forGetter(s -> s.diseases)
    ).apply(i, DiseaseState::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, DiseaseState> STREAM_CODEC = StreamCodec.of(
            (buf, s) -> {
                buf.writeVarInt(s.diseases.size());
                for (ActiveDisease d : s.diseases) {
                    buf.writeUtf(d.id().toString());
                    buf.writeVarInt(d.stage());
                    buf.writeVarInt(d.stageTicks());
                }
            },
            buf -> {
                DiseaseState s = new DiseaseState();
                int count = buf.readVarInt();
                for (int i = 0; i < count; i++) {
                    Identifier id = Identifier.parse(buf.readUtf());
                    int stage = buf.readVarInt();
                    int ticks = buf.readVarInt();
                    s.diseases.add(new ActiveDisease(id, stage, ticks));
                }
                return s;
            }
    );

    public List<ActiveDisease> diseases() {
        return new ArrayList<>(diseases);
    }

    public void addDisease(Identifier id) {
        diseases.removeIf(d -> d.id().equals(id));
        diseases.add(new ActiveDisease(id, 0, 0));
    }

    public boolean has(Identifier id) {
        return diseases.stream().anyMatch(d -> d.id().equals(id));
    }

    public void cure(Identifier id) {
        diseases.removeIf(d -> d.id().equals(id));
    }

    public void tickDiseases(DiseaseRegistry registry) {
        for (int i = 0; i < diseases.size(); i++) {
            ActiveDisease d = diseases.get(i);
            DiseaseRegistry.Disease def = registry.getDisease(d.id());
            if (def == null) {
                continue;
            }

            int nextStageTicks = def.stageDurationTicks(d.stage());
            if (d.stageTicks() >= nextStageTicks && d.stage() < def.stages().size() - 1) {
                diseases.set(i, d.nextStage());
            } else {
                diseases.set(i, d.tick());
            }
        }
    }

    public int countDiseaseStage(Identifier id, int stage) {
        return (int) diseases.stream()
                .filter(d -> d.id().equals(id) && d.stage() == stage)
                .count();
    }
}
