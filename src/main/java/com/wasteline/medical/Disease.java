package com.wasteline.medical;

import java.util.List;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.wasteline.WastelineMod;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.effect.MobEffect;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;

/**
 * A disease, defined in datapack JSON at {@code data/<namespace>/wasteline/disease/<name>.json}.
 * Server owners can add, remove or retune diseases without code.
 *
 * <p>A disease runs through its stages; each stage applies symptoms. After the last
 * stage it either moves on to another disease ({@code progresses_to}), wears off
 * ({@code recovers_naturally}), or stays. While any medication in {@code cured_by}
 * is active, recovery time builds up; at {@code recovery_seconds} the disease is gone.
 */
@EventBusSubscriber(modid = WastelineMod.MOD_ID)
public record Disease(
        List<Stage> stages,
        List<Identifier> curedBy,
        int recoverySeconds,
        Optional<Identifier> progressesTo,
        boolean recoversNaturally,
        Optional<Contagion> contagion) {

    public static final ResourceKey<Registry<Disease>> REGISTRY_KEY =
            ResourceKey.createRegistryKey(WastelineMod.id("disease"));

    /** One mob effect applied while a stage is active. */
    public record Symptom(Holder<MobEffect> effect, int amplifier) {
        public static final Codec<Symptom> CODEC = RecordCodecBuilder.create(i -> i.group(
                MobEffect.CODEC.fieldOf("effect").forGetter(Symptom::effect),
                Codec.intRange(0, 9).optionalFieldOf("amplifier", 0).forGetter(Symptom::amplifier)
        ).apply(i, Symptom::new));
    }

    /** One stage; drains are per second. */
    public record Stage(int durationSeconds, List<Symptom> effects, float energyDrain, float waterDrain,
                        float healthDrain, float vomitChancePerMinute) {
        public static final Codec<Stage> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(1, 1_000_000).fieldOf("duration_seconds").forGetter(Stage::durationSeconds),
                Symptom.CODEC.listOf().optionalFieldOf("effects", List.of()).forGetter(Stage::effects),
                Codec.FLOAT.optionalFieldOf("energy_drain", 0f).forGetter(Stage::energyDrain),
                Codec.FLOAT.optionalFieldOf("water_drain", 0f).forGetter(Stage::waterDrain),
                Codec.FLOAT.optionalFieldOf("health_drain", 0f).forGetter(Stage::healthDrain),
                Codec.floatRange(0f, 1f).optionalFieldOf("vomit_chance_per_minute", 0f).forGetter(Stage::vomitChancePerMinute)
        ).apply(i, Stage::new));
    }

    /** Spreads to survivors within {@code radius} blocks with this chance per minute. */
    public record Contagion(float radius, float chancePerMinute) {
        public static final Codec<Contagion> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.floatRange(0f, 64f).fieldOf("radius").forGetter(Contagion::radius),
                Codec.floatRange(0f, 1f).fieldOf("chance_per_minute").forGetter(Contagion::chancePerMinute)
        ).apply(i, Contagion::new));
    }

    public static final Codec<Disease> CODEC = RecordCodecBuilder.create(i -> i.group(
            Stage.CODEC.listOf(1, 32).fieldOf("stages").forGetter(Disease::stages),
            Identifier.CODEC.listOf().optionalFieldOf("cured_by", List.of()).forGetter(Disease::curedBy),
            Codec.intRange(1, 1_000_000).optionalFieldOf("recovery_seconds", 120).forGetter(Disease::recoverySeconds),
            Identifier.CODEC.optionalFieldOf("progresses_to").forGetter(Disease::progressesTo),
            Codec.BOOL.optionalFieldOf("recovers_naturally", false).forGetter(Disease::recoversNaturally),
            Contagion.CODEC.optionalFieldOf("contagion").forGetter(Disease::contagion)
    ).apply(i, Disease::new));

    public Stage stage(int index) {
        return stages.get(Math.clamp(index, 0, stages.size() - 1));
    }

    @SubscribeEvent
    static void registerRegistry(DataPackRegistryEvent.NewRegistry event) {
        // Server-side only (no network codec): clients just see disease ids in the synced medical state.
        event.dataPackRegistry(REGISTRY_KEY, CODEC);
    }
}
