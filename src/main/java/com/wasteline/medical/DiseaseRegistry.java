package com.wasteline.medical;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.wasteline.WastelineMod;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Registry of diseases, loaded from datapack JSON in data/wasteline/diseases/
 * Diseases have stages, duration per stage, symptoms (mob effects) and cures.
 */
public final class DiseaseRegistry extends SavedData {
    private static final String FILE_NAME = "wasteline_diseases";

    public record Stage(String name, int durationTicks, List<String> symptoms) {
        public static final com.mojang.serialization.MapCodec<Stage> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.STRING.fieldOf("name").forGetter(Stage::name),
                Codec.INT.fieldOf("duration_ticks").forGetter(Stage::durationTicks),
                Codec.STRING.listOf().fieldOf("symptoms").forGetter(Stage::symptoms)
        ).apply(i, Stage::new));
        
        public static com.mojang.serialization.Codec<Stage> codec() {
            return CODEC.codec();
        }
    }

    public record Disease(String name, List<Stage> stages, List<String> cures, boolean contagious) {
        public static final com.mojang.serialization.MapCodec<Disease> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.STRING.fieldOf("name").forGetter(Disease::name),
                Stage.codec().listOf().fieldOf("stages").forGetter(Disease::stages),
                Codec.STRING.listOf().fieldOf("cures").forGetter(Disease::cures),
                Codec.BOOL.optionalFieldOf("contagious", false).forGetter(Disease::contagious)
        ).apply(i, Disease::new));

        public int stageDurationTicks(int stage) {
            if (stage >= 0 && stage < stages.size()) {
                return stages.get(stage).durationTicks();
            }
            return 1200; // default 60 seconds
        }
    }

    private Map<Identifier, Disease> diseases = new HashMap<>();

    public DiseaseRegistry() {
    }

    public static DiseaseRegistry get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new net.minecraft.world.level.saveddata.SavedDataType<>(
                        WastelineMod.id("diseases"),
                        DiseaseRegistry::new,
                        null
                )
        );
    }

    public void registerDisease(Identifier id, Disease def) {
        diseases.put(id, def);
        setDirty();
    }

    public Disease getDisease(Identifier id) {
        return diseases.get(id);
    }

    public Map<Identifier, Disease> allDiseases() {
        return new HashMap<>(diseases);
    }
}
