package com.wasteline.scarcity;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.wasteline.WastelineMod;
import com.wasteline.config.WastelineConfig;
import com.wasteline.registry.WastelineAttachments;
import com.wasteline.registry.WastelineDataMaps;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Runs the Scarcity Engine on the overworld and finds spawn points in new chunks. */
@EventBusSubscriber(modid = WastelineMod.MOD_ID)
public final class ScarcityEvents {

    /** On loot item entities: which loot type, and when it despawns. */
    public record LootTag(Identifier type, long expiresAt) {
        public static final LootTag NONE = new LootTag(WastelineMod.id("none"), 0L);
        public static final MapCodec<LootTag> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Identifier.CODEC.fieldOf("type").forGetter(LootTag::type),
                Codec.LONG.fieldOf("expires_at").forGetter(LootTag::expiresAt)
        ).apply(i, LootTag::new));
    }

    private static ScarcityEngine.Report lastReport = new ScarcityEngine.Report(0, 0, 0, 0);

    private ScarcityEvents() {
    }

    public static ScarcityEngine.Report lastReport() {
        return lastReport;
    }

    public static ScarcityEngine.Budget budgetFromConfig() {
        return new ScarcityEngine.Budget(WastelineConfig.SPAWN_ATTEMPTS_PER_TICK.get(),
                WastelineConfig.CLEANUP_CHECKS_PER_TICK.get(), WastelineConfig.MAX_SPAWNS_PER_RESTOCK.get(),
                WastelineConfig.EXCLUSION_RADIUS.get(), WastelineConfig.LOOT_MULTIPLIER.get());
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (!WastelineConfig.SCARCITY_ENABLED.get()) {
            return;
        }
        ServerLevel level = event.getServer().overworld();
        lastReport = ScarcityEngine.tick(new LevelWorld(level), LootLedger.get(level), SpawnPoints.get(level),
                ScarcityData.lootTypes(), budgetFromConfig());
    }

    /** Loot whose lifetime ran out while its chunk was unloaded never comes back. */
    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        Entity e = event.getEntity();
        if (e instanceof ItemEntity && event.loadedFromDisk() && e.hasData(WastelineAttachments.LOOT)
                && event.getLevel().getGameTime() >= e.getData(WastelineAttachments.LOOT).expiresAt()) {
            event.setCanceled(true);
        }
    }

    /** New overworld chunks: marker blocks (beds, workstations, ...) become spawn points. */
    @SubscribeEvent
    static void onChunkLoad(ChunkEvent.Load event) {
        if (!event.isNewChunk() || !(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            return;
        }
        SpawnPoints points = SpawnPoints.get(level);
        if (points.size() >= WastelineConfig.MAX_SPAWN_POINTS.get()) {
            return;
        }
        for (Found f : findMarkers(event.getChunk())) {
            points.add(f.pos(), f.usage());
        }
    }

    record Found(BlockPos pos, List<String> usage) {
    }

    /** Scans only the chunk sections whose palette contains a marker block. */
    static List<Found> findMarkers(ChunkAccess chunk) {
        List<Found> out = new ArrayList<>();
        LevelChunkSection[] sections = chunk.getSections();
        for (int si = 0; si < sections.length; si++) {
            LevelChunkSection section = sections[si];
            if (section == null || section.hasOnlyAir() || !section.maybeHas(ScarcityEvents::isMarker)) {
                continue;
            }
            int baseY = chunk.getSectionYFromSectionIndex(si) << 4;
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        BlockState state = section.getBlockState(x, y, z);
                        WastelineDataMaps.LootPoint lp = marker(state);
                        if (lp != null) {
                            out.add(new Found(new BlockPos(chunk.getPos().getMinBlockX() + x, baseY + y + 1,
                                    chunk.getPos().getMinBlockZ() + z), lp.usage()));
                        }
                    }
                }
            }
        }
        return out;
    }

    private static boolean isMarker(BlockState state) {
        return marker(state) != null;
    }

    private static @Nullable WastelineDataMaps.LootPoint marker(BlockState state) {
        return state.getBlock().builtInRegistryHolder().getData(WastelineDataMaps.LOOT_POINT);
    }

    /** Loot tier at a position: JSON zones win, otherwise distance rings around world spawn. */
    public static int tierAt(ServerLevel level, BlockPos pos) {
        int best = -1;
        for (ScarcityData.Zone z : ScarcityData.zones()) {
            long dx = pos.getX() - z.x(), dz = pos.getZ() - z.z();
            if (dx * dx + dz * dz <= (long) z.radius() * z.radius()) {
                best = Math.max(best, z.tier());
            }
        }
        if (best > 0) {
            return best;
        }
        BlockPos spawn = level.getRespawnData().pos();
        double dist = Math.sqrt(spawn.distSqr(new BlockPos(pos.getX(), spawn.getY(), pos.getZ())));
        for (String ring : WastelineConfig.TIER_RINGS.get()) {
            try {
                String[] p = ring.split(":");
                if (dist <= Double.parseDouble(p[0].trim())) {
                    return Integer.parseInt(p[1].trim());
                }
            } catch (RuntimeException ignored) {
                // a bad entry is skipped; the config validator already flags it
            }
        }
        return WastelineConfig.OUTER_TIER.get();
    }

    /** The real world behind the engine. */
    public static final class LevelWorld implements ScarcityEngine.LootWorld {
        private final ServerLevel level;

        public LevelWorld(ServerLevel level) {
            this.level = level;
        }

        @Override public long gameTime() { return level.getGameTime(); }
        @Override public RandomSource random() { return level.getRandom(); }
        @Override public boolean isLoaded(BlockPos pos) { return level.isPositionEntityTicking(pos); }

        @Override
        public boolean nearPlayer(BlockPos pos, int radius) {
            double r2 = (double) radius * radius;
            for (ServerPlayer p : level.players()) {
                if (!p.isSpectator() && p.distanceToSqr(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5) <= r2) {
                    return true;
                }
            }
            return false;
        }

        @Override public int tier(BlockPos pos) { return tierAt(level, pos); }

        @Override
        public @Nullable UUID spawn(BlockPos pos, ItemStack stack, Identifier type, long expiresAt) {
            if (!level.getBlockState(pos).isAir()) {
                return null; // the spot got built over
            }
            ItemEntity item = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.05, pos.getZ() + 0.5, stack, 0, 0, 0);
            item.setUnlimitedLifetime();
            item.setData(WastelineAttachments.LOOT, new LootTag(type, expiresAt));
            return level.addFreshEntity(item) ? item.getUUID() : null;
        }

        @Override
        public boolean exists(UUID entity, BlockPos pos) {
            Entity e = level.getEntity(entity);
            return e != null && e.isAlive();
        }

        @Override
        public void discard(UUID entity, BlockPos pos) {
            Entity e = level.getEntity(entity);
            if (e != null) {
                e.discard();
            }
        }
    }
}
