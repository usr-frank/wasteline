package com.wasteline.world;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.wasteline.registry.WastelineWorldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * Structure type {@code wasteline:settlement}: a town or a military zone, laid out by
 * {@link SettlementLayout} and drawn by {@link SettlementPiece}. Which one is set by {@code layout} in the
 * structure JSON ({@code data/wasteline/worldgen/structure/}); where they appear is set by the structure
 * sets and biome tags, so server owners can tune spacing and biomes with a datapack.
 */
public class Settlement extends Structure {
    public enum Layout implements StringRepresentable {
        TOWN, MILITARY;

        public static final Codec<Layout> CODEC = StringRepresentable.fromEnum(Layout::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final MapCodec<Settlement> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            Layout.CODEC.fieldOf("layout").forGetter(s -> s.layout),
            Codec.intRange(1, 100).optionalFieldOf("min_buildings", 4).forGetter(s -> s.minBuildings)
    ).apply(i, Settlement::new));

    private final Layout layout;
    private final int minBuildings;

    public Settlement(StructureSettings settings, Layout layout, int minBuildings) {
        super(settings);
        this.layout = layout;
        this.minBuildings = minBuildings;
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int cx = context.chunkPos().getMiddleBlockX();
        int cz = context.chunkPos().getMiddleBlockZ();
        ChunkGenerator generator = context.chunkGenerator();
        int sea = generator.getSeaLevel();
        List<SettlementLayout.Plan> plans = switch (layout) {
            case TOWN -> SettlementLayout.town(cx, cz, context.random(),
                    (x, z) -> generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState()), sea);
            case MILITARY -> SettlementLayout.military(cx, cz, context.random(),
                    (x, z) -> generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState()), sea);
        };
        long buildings = plans.stream().filter(p -> p.part().isBuilding()).count();
        if (buildings < minBuildings) {
            return Optional.empty();
        }
        int y = plans.get(0).box().minY();
        return Optional.of(new GenerationStub(new BlockPos(cx, y, cz),
                builder -> plans.forEach(p -> builder.addPiece(new SettlementPiece(p)))));
    }

    @Override
    public StructureType<?> type() {
        return WastelineWorldgen.SETTLEMENT.get();
    }
}
