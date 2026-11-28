package com.wasteline.world;

import java.util.List;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.wasteline.registry.WastelineWorldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/**
 * Structure type {@code wasteline:road_network}: the paved roads between towns, generated one chunk at a time
 * (its structure set places a candidate in every chunk). Which towns are joined, and where, comes from the
 * {@code towns} structure set's own placement, worked out by {@link RoadPlanner}.
 */
public class RoadNetwork extends Structure {
    public static final MapCodec<RoadNetwork> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            ResourceKey.codec(Registries.STRUCTURE_SET).fieldOf("towns").forGetter(s -> s.towns),
            Codec.intRange(0, 4096).optionalFieldOf("spawn_clearance", 100).forGetter(s -> s.spawnClearance)
    ).apply(i, RoadNetwork::new));

    private final ResourceKey<StructureSet> towns;
    private final int spawnClearance;

    public RoadNetwork(StructureSettings settings, ResourceKey<StructureSet> towns, int spawnClearance) {
        super(settings);
        this.towns = towns;
        this.spawnClearance = spawnClearance;
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        Optional<StructureSet> set = context.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET).getOptional(towns);
        if (set.isEmpty() || !(set.get().placement() instanceof RandomSpreadStructurePlacement grid)) {
            return Optional.empty();
        }
        long seed = context.seed();
        int spacing = grid.spacing();
        RoadPlanner.TownGrid centers = (cx, cz) -> {
            ChunkPos c = grid.getPotentialStructureChunk(seed, cx * spacing, cz * spacing);
            return new int[] {c.getMiddleBlockX(), c.getMiddleBlockZ()};
        };
        ChunkGenerator generator = context.chunkGenerator();
        ChunkPos chunk = context.chunkPos();
        List<SettlementLayout.Plan> tiles = RoadPlanner.tilesInChunk(chunk.x(), chunk.z(), spacing, centers,
                (x, z) -> generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState()),
                generator.getSeaLevel(), spawnClearance);
        if (tiles.isEmpty()) {
            return Optional.empty();
        }
        BlockPos at = tiles.get(0).box().getCenter();
        return Optional.of(new GenerationStub(at, builder -> tiles.forEach(t -> builder.addPiece(new SettlementPiece(t)))));
    }

    @Override
    public StructureType<?> type() {
        return WastelineWorldgen.ROAD_NETWORK.get();
    }
}
