package com.wasteline.scarcity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.wasteline.WastelineMod;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Where loot may appear: positions tagged by usage (town, medic, industrial, farm, hunting,
 * police, military). Discovered from marker blocks in newly generated chunks, or placed by
 * admins. Saved per dimension.
 */
public final class SpawnPoints extends SavedData {

    public record Point(BlockPos pos, List<String> usage) {
        public static final Codec<Point> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(Point::pos),
                Codec.STRING.listOf().fieldOf("usage").forGetter(Point::usage)
        ).apply(i, Point::new));
    }

    private final List<Point> points = new ArrayList<>();
    // Derived indexes, rebuilt on load.
    private final Map<String, List<Point>> byUsage = new HashMap<>();
    private final Set<BlockPos> positions = new HashSet<>();

    public SpawnPoints() {
    }

    private SpawnPoints(List<Point> loaded) {
        loaded.forEach(this::index);
    }

    private static final Codec<SpawnPoints> CODEC = RecordCodecBuilder.create(i -> i.group(
            Point.CODEC.listOf().optionalFieldOf("points", List.of()).forGetter(s -> s.points)
    ).apply(i, SpawnPoints::new));

    public static final SavedDataType<SpawnPoints> TYPE =
            new SavedDataType<>(WastelineMod.id("spawn_points"), SpawnPoints::new, CODEC);

    public static SpawnPoints get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    private void index(Point p) {
        if (positions.add(p.pos())) {
            points.add(p);
            for (String u : p.usage()) {
                byUsage.computeIfAbsent(u, k -> new ArrayList<>()).add(p);
            }
        }
    }

    /** Adds a point unless one already exists there. Returns true if added. */
    public boolean add(BlockPos pos, List<String> usage) {
        int before = points.size();
        index(new Point(pos.immutable(), List.copyOf(usage)));
        if (points.size() != before) {
            setDirty();
            return true;
        }
        return false;
    }

    /** Removes every point within {@code radius} blocks. Returns how many. */
    public int removeNear(BlockPos center, double radius) {
        List<Point> keep = new ArrayList<>();
        int removed = 0;
        for (Point p : points) {
            if (p.pos().distSqr(center) <= radius * radius) {
                removed++;
            } else {
                keep.add(p);
            }
        }
        if (removed > 0) {
            points.clear();
            byUsage.clear();
            positions.clear();
            keep.forEach(this::index);
            setDirty();
        }
        return removed;
    }

    public void clear() {
        points.clear();
        byUsage.clear();
        positions.clear();
        setDirty();
    }

    public int size() { return points.size(); }
    public List<Point> withUsage(String usage) { return byUsage.getOrDefault(usage, List.of()); }
    public Map<String, Integer> countsByUsage() {
        Map<String, Integer> out = new HashMap<>();
        byUsage.forEach((k, v) -> out.put(k, v.size()));
        return out;
    }
}
