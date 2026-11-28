package com.wasteline.hazard;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.wasteline.WastelineMod;

import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;

/**
 * Gas zones in the overworld: static ones from {@code data/<ns>/wasteline/hazard/gas_zones/*.json}
 * (arrays of {x, z, radius}), dynamic ones saved here with their warning/active/end times.
 */
@EventBusSubscriber(modid = WastelineMod.MOD_ID)
public final class GasZones extends SavedData {
    private static volatile List<GasRules.Zone> staticZones = List.of();

    private final List<GasRules.Zone> dynamic = new ArrayList<>();
    private long nextDynamicAt;

    public GasZones() {
    }

    private GasZones(List<GasRules.Zone> zones, long next) {
        dynamic.addAll(zones);
        nextDynamicAt = next;
    }

    private static final Codec<GasZones> CODEC = RecordCodecBuilder.create(i -> i.group(
            GasRules.Zone.CODEC.listOf().optionalFieldOf("dynamic", List.of()).forGetter(z -> z.dynamic),
            Codec.LONG.optionalFieldOf("next_dynamic_at", 0L).forGetter(z -> z.nextDynamicAt)
    ).apply(i, GasZones::new));

    public static final SavedDataType<GasZones> TYPE = new SavedDataType<>(WastelineMod.id("gas_zones"), GasZones::new, CODEC);

    public static GasZones get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    /** Every zone that is warning or active right now (static + dynamic). */
    public List<GasRules.Zone> all(long now) {
        List<GasRules.Zone> out = new ArrayList<>(staticZones);
        for (GasRules.Zone z : dynamic) {
            if (z.phase(now) != GasRules.Phase.ENDED) {
                out.add(z);
            }
        }
        return out;
    }

    public List<GasRules.Zone> dynamicZones() { return List.copyOf(dynamic); }

    public void addDynamic(GasRules.Zone z) {
        dynamic.add(z);
        setDirty();
    }

    /** Drops ended zones. Returns true if any were removed. */
    public boolean prune(long now) {
        boolean removed = dynamic.removeIf(z -> z.phase(now) == GasRules.Phase.ENDED);
        if (removed) {
            setDirty();
        }
        return removed;
    }

    public long nextDynamicAt() { return nextDynamicAt; }
    public void setNextDynamicAt(long t) { nextDynamicAt = t; setDirty(); }

    public static List<GasRules.Zone> staticZones() { return staticZones; }

    @SubscribeEvent
    static void addListener(AddServerReloadListenersEvent event) {
        event.addListener(WastelineMod.id("gas_zones"), new SimpleJsonResourceReloadListener<List<GasRules.Zone>>(
                GasRules.Zone.CODEC.listOf(), FileToIdConverter.json("wasteline/hazard/gas_zones")) {
            @Override
            protected void apply(Map<Identifier, List<GasRules.Zone>> data, ResourceManager manager, ProfilerFiller profiler) {
                List<GasRules.Zone> out = new ArrayList<>();
                data.values().forEach(out::addAll);
                staticZones = List.copyOf(out);
            }
        });
    }
}
