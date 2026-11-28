package com.wasteline.world;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.IntBinaryOperator;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.wasteline.registry.WastelineWorldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * Structure type {@code wasteline:settlement}: a town, coastal hamlet or military zone, laid out by
 * {@link SettlementLayout} and drawn by {@link SettlementPiece}. Which one is set by {@code layout} in the
 * structure JSON ({@code data/wasteline/worldgen/structure/}); where they appear is set by the structure
 * sets and biome tags, so server owners can tune spacing and biomes with a datapack.
 */
public class Settlement extends Structure {
    public enum Layout implements StringRepresentable {
        TOWN, MILITARY, HAMLET, CITY;

        public static final Codec<Layout> CODEC = StringRepresentable.fromEnum(Layout::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final MapCodec<Settlement> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            Layout.CODEC.fieldOf("layout").forGetter(s -> s.layout),
            Codec.intRange(1, 100).optionalFieldOf("min_buildings", 4).forGetter(s -> s.minBuildings),
            Codec.intRange(0, 512).optionalFieldOf("near_ocean", 0).forGetter(s -> s.nearOcean),
            Codec.intRange(0, 256).optionalFieldOf("search", 0).forGetter(s -> s.search)
    ).apply(i, Settlement::new));

    private final Layout layout;
    private final int minBuildings;
    /** If above 0, the site must have ocean within this many blocks (coastal hamlets). */
    private final int nearOcean;
    /** If above 0, also try sites on a 32-block grid within this many blocks and keep the best one. */
    private final int search;

    public Settlement(StructureSettings settings, Layout layout, int minBuildings, int nearOcean, int search) {
        super(settings);
        this.layout = layout;
        this.minBuildings = minBuildings;
        this.nearOcean = nearOcean;
        this.search = search;
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int cx = context.chunkPos().getMiddleBlockX();
        int cz = context.chunkPos().getMiddleBlockZ();
        ChunkGenerator generator = context.chunkGenerator();
        int sea = generator.getSeaLevel();
        if (nearOcean > 0 && !oceanNear(context, cx, cz, sea)) {
            return Optional.empty();
        }
        IntBinaryOperator ground = (x, z) -> generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG,
                context.heightAccessor(), context.randomState());
        // Try the site (and, with "search", nearby ones); keep the plan that fits the most buildings.
        long seed = context.random().nextLong();
        List<SettlementLayout.Plan> best = List.of();
        long bestCount = -1;
        int bestX = cx, bestZ = cz;
        for (int ox = -search; ox <= search; ox += 32) {
            for (int oz = -search; oz <= search; oz += 32) {
                int x = cx + ox, z = cz + oz;
                // Minecraft re-checks the biome at the chosen centre, so skip sites centred on a river, a rocky
                // shore or anything else the structure's biome list doesn't allow.
                if (!context.validBiome().test(context.biomeSource().getNoiseBiome(QuartPos.fromBlock(x),
                        QuartPos.fromBlock(ground.applyAsInt(x, z)), QuartPos.fromBlock(z), context.randomState().sampler()))) {
                    continue;
                }
                List<SettlementLayout.Plan> plans = plan(x, z, RandomSource.create(seed), ground, sea, context.seed());
                long n = plans.stream().filter(p -> p.part().isBuilding()).count();
                if (n > bestCount) {
                    best = plans;
                    bestCount = n;
                    bestX = cx + ox;
                    bestZ = cz + oz;
                }
            }
        }
        if (bestCount < minBuildings) {
            return Optional.empty();
        }
        // Every piece carries the place name, so it can be shown when a survivor walks in (see PlaceNames).
        String placeName = layout == Layout.MILITARY ? "Restricted area" : SettlementNames.name(context.seed(), bestX, bestZ);
        List<SettlementLayout.Plan> chosen = best.stream()
                .map(p -> p.label().isEmpty() ? new SettlementLayout.Plan(p.part(), p.box(), p.facing(), placeName) : p).toList();
        // The structure's biome is checked at this position: the centre of the chosen site.
        BlockPos at = new BlockPos(bestX, ground.applyAsInt(bestX, bestZ), bestZ);
        return Optional.of(new GenerationStub(at, builder -> chosen.forEach(p -> builder.addPiece(new SettlementPiece(p)))));
    }

    private List<SettlementLayout.Plan> plan(int cx, int cz, RandomSource random, IntBinaryOperator ground, int sea, long seed) {
        String name = SettlementNames.name(seed, cx, cz);
        return switch (layout) {
            case TOWN -> SettlementLayout.town(cx, cz, random, ground, sea, false, name);
            case CITY -> SettlementLayout.town(cx, cz, random, ground, sea, true, name);
            case MILITARY -> SettlementLayout.military(cx, cz, random, ground, sea);
            case HAMLET -> SettlementLayout.hamlet(cx, cz, random, ground, sea, name);
        };
    }

    /** Whether an ocean biome lies within {@code nearOcean} blocks (checked at 8 points on two rings; cheap, no chunks). */
    private boolean oceanNear(GenerationContext context, int cx, int cz, int sea) {
        for (int ring = 1; ring <= 2; ring++) {
            int r = nearOcean * ring / 2;
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4;
                int x = cx + (int) Math.round(Math.cos(a) * r), z = cz + (int) Math.round(Math.sin(a) * r);
                if (context.biomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(sea), QuartPos.fromBlock(z),
                        context.randomState().sampler()).is(BiomeTags.IS_OCEAN)) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public StructureType<?> type() {
        return WastelineWorldgen.SETTLEMENT.get();
    }
}
