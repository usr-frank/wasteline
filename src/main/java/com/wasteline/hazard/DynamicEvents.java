package com.wasteline.hazard;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.wasteline.WastelineMod;
import com.wasteline.config.WastelineConfig;
import com.wasteline.infected.Infected;
import com.wasteline.infected.InfectedKind;
import com.wasteline.registry.WastelineEntities;
import com.wasteline.scarcity.ScarcityData;

import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Dynamic events: a helicopter crash, a police wreck or a convoy appears away from every
 * player, marked by tall signal smoke, with loot and infected guards. After its lifetime it is
 * cleared away (blocks, leftover loot, guards), but only once no player is close.
 */
@EventBusSubscriber(modid = WastelineMod.MOD_ID)
public final class DynamicEvents extends SavedData {

    public enum Kind implements StringRepresentable {
        HELI_CRASH("military", InfectedKind.SOLDIER),
        POLICE_WRECK("police", InfectedKind.POLICE),
        CONVOY("military", InfectedKind.SOLDIER);

        public static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);
        final String lootUsage;
        final InfectedKind guards;

        Kind(String lootUsage, InfectedKind guards) {
            this.lootUsage = lootUsage;
            this.guards = guards;
        }

        @Override public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    public record Active(Kind kind, BlockPos center, List<BlockPos> blocks, List<UUID> entities, long expiresAt) {
        public static final Codec<Active> CODEC = RecordCodecBuilder.create(i -> i.group(
                Kind.CODEC.fieldOf("kind").forGetter(Active::kind),
                BlockPos.CODEC.fieldOf("center").forGetter(Active::center),
                BlockPos.CODEC.listOf().fieldOf("blocks").forGetter(Active::blocks),
                UUIDUtil.CODEC.listOf().fieldOf("entities").forGetter(Active::entities),
                Codec.LONG.fieldOf("expires_at").forGetter(Active::expiresAt)
        ).apply(i, Active::new));
    }

    private final List<Active> active = new ArrayList<>();
    private long nextAt;

    public DynamicEvents() {
    }

    private DynamicEvents(List<Active> loaded, long next) {
        active.addAll(loaded);
        nextAt = next;
    }

    private static final Codec<DynamicEvents> CODEC = RecordCodecBuilder.create(i -> i.group(
            Active.CODEC.listOf().optionalFieldOf("active", List.of()).forGetter(d -> d.active),
            Codec.LONG.optionalFieldOf("next_at", 0L).forGetter(d -> d.nextAt)
    ).apply(i, DynamicEvents::new));

    public static final SavedDataType<DynamicEvents> TYPE =
            new SavedDataType<>(WastelineMod.id("dynamic_events"), DynamicEvents::new, CODEC);

    public static DynamicEvents get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    public List<Active> active() { return List.copyOf(active); }

    // ------------------------------------------------------------ scheduling

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (!WastelineConfig.DYNAMIC_EVENTS.get()) {
            return;
        }
        ServerLevel level = event.getServer().overworld();
        long now = level.getGameTime();
        DynamicEvents events = get(level);
        if (now % 200 == 0) {
            events.cleanup(level, now);
        }
        if (events.nextAt == 0) {
            events.nextAt = now + HazardEvents.randomDelay(level.getRandom(), WastelineConfig.EVENT_INTERVAL.get());
            events.setDirty();
        } else if (now >= events.nextAt) {
            events.nextAt = now + HazardEvents.randomDelay(level.getRandom(), WastelineConfig.EVENT_INTERVAL.get());
            events.setDirty();
            if (events.active.size() < WastelineConfig.EVENT_MAX_ACTIVE.get()) {
                Kind kind = Kind.values()[level.getRandom().nextInt(Kind.values().length)];
                BlockPos spot = pickLocation(level.getRandom(), level.getRespawnData().pos(),
                        WastelineConfig.EVENT_SEARCH_RADIUS.get(), positions(level), WastelineConfig.EVENT_MIN_PLAYER_DISTANCE.get(), 16);
                if (spot != null) {
                    events.start(level, kind, spot, now);
                }
            }
        }
    }

    static List<Vec3> positions(ServerLevel level) {
        List<Vec3> out = new ArrayList<>();
        for (ServerPlayer p : level.players()) {
            out.add(p.position());
        }
        return out;
    }

    /** A random spot within {@code radius} of {@code center} at least {@code minDistance} from every player, or null. */
    public static @Nullable BlockPos pickLocation(RandomSource r, BlockPos center, int radius, List<Vec3> players,
                                                  int minDistance, int attempts) {
        for (int i = 0; i < attempts; i++) {
            int x = center.getX() + r.nextInt(2 * radius + 1) - radius;
            int z = center.getZ() + r.nextInt(2 * radius + 1) - radius;
            if (farFromAll(players, x, z, minDistance)) {
                return new BlockPos(x, 0, z);
            }
        }
        return null;
    }

    static boolean farFromAll(List<Vec3> players, double x, double z, int minDistance) {
        for (Vec3 p : players) {
            double dx = p.x - x, dz = p.z - z;
            if (dx * dx + dz * dz < (double) minDistance * minDistance) {
                return false;
            }
        }
        return true;
    }

    // ------------------------------------------------------------ building and clearing

    /** Builds an event at x/z (surface found here), with smoke, loot and guards. Public for tests and admins. */
    public Active start(ServerLevel level, Kind kind, BlockPos xz, long now) {
        level.getChunk(xz.getX() >> 4, xz.getZ() >> 4);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, xz.getX(), xz.getZ());
        BlockPos base = new BlockPos(xz.getX(), y, xz.getZ());
        List<BlockPos> placed = new ArrayList<>();
        for (Piece piece : layout(kind)) {
            BlockPos at = base.offset(piece.dx(), piece.dy(), piece.dz());
            BlockState there = level.getBlockState(at);
            if (there.isAir() || there.canBeReplaced()) {
                level.setBlockAndUpdate(at, piece.state());
                placed.add(at);
            }
        }
        List<UUID> entities = new ArrayList<>();
        RandomSource r = level.getRandom();
        // Loot around the wreck, from the Scarcity Engine's types of the matching usage.
        List<ScarcityData.LootType> loot = ScarcityData.lootTypes().values().stream()
                .filter(t -> t.usage().contains(kind.lootUsage)).toList();
        for (int i = 0; i < 4 + r.nextInt(4) && !loot.isEmpty(); i++) {
            ScarcityData.LootType t = loot.get(r.nextInt(loot.size()));
            ItemStack stack = t.item().create();
            ItemEntity item = new ItemEntity(level, base.getX() + r.nextInt(9) - 4 + 0.5, base.getY() + 1.5,
                    base.getZ() + r.nextInt(9) - 4 + 0.5, stack);
            item.setUnlimitedLifetime();
            if (level.addFreshEntity(item)) {
                entities.add(item.getUUID());
            }
        }
        for (int i = 0; i < 3 + r.nextInt(3); i++) {
            Infected guard = WastelineEntities.infected(kind.guards).create(level, EntitySpawnReason.EVENT);
            if (guard != null) {
                guard.snapTo(base.getX() + r.nextInt(11) - 5 + 0.5, base.getY() + 1, base.getZ() + r.nextInt(11) - 5 + 0.5, r.nextFloat() * 360f, 0);
                guard.finalizeSpawn(level, level.getCurrentDifficultyAt(base), EntitySpawnReason.EVENT, null);
                guard.setPersistenceRequired();
                if (level.addFreshEntity(guard)) {
                    entities.add(guard.getUUID());
                }
            }
        }
        Active a = new Active(kind, base, placed, entities, now + WastelineConfig.EVENT_LIFETIME.get() * 20L);
        active.add(a);
        setDirty();
        WastelineMod.LOGGER.info("Dynamic event {} at {}", kind.getSerializedName(), base.toShortString());
        return a;
    }

    /** Clears expired events that no player is near. Returns how many were cleared. */
    public int cleanup(ServerLevel level, long now) {
        int cleared = 0;
        List<Vec3> players = positions(level);
        for (Active a : List.copyOf(active)) {
            if (now >= a.expiresAt() && farFromAll(players, a.center().getX(), a.center().getZ(),
                    WastelineConfig.EVENT_MIN_PLAYER_DISTANCE.get()) && level.isLoaded(a.center())) {
                clear(level, a);
                active.remove(a);
                setDirty();
                cleared++;
            }
        }
        return cleared;
    }

    static void clear(ServerLevel level, Active a) {
        for (BlockPos p : a.blocks()) {
            level.removeBlock(p, false);
        }
        for (UUID id : a.entities()) {
            Entity e = level.getEntity(id);
            if (e != null) {
                e.discard();
            }
        }
    }

    record Piece(int dx, int dy, int dz, BlockState state) {
    }

    /** Block layouts: a rough shape plus a signal campfire (lit, over hay) for tall smoke. */
    static List<Piece> layout(Kind kind) {
        List<Piece> out = new ArrayList<>();
        BlockState smoke = Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true).setValue(CampfireBlock.SIGNAL_FIRE, true);
        switch (kind) {
            case HELI_CRASH -> {
                fill(out, -2, 0, -1, 2, 1, 1, Blocks.GRAY_CONCRETE.defaultBlockState());
                fill(out, 3, 1, 0, 6, 1, 0, Blocks.IRON_BARS.defaultBlockState());
                fill(out, -4, 2, 0, 4, 2, 0, Blocks.IRON_BARS.defaultBlockState());
                out.add(new Piece(0, 0, 3, Blocks.HAY_BLOCK.defaultBlockState()));
                out.add(new Piece(0, 1, 3, smoke));
            }
            case POLICE_WRECK -> {
                fill(out, -2, 0, -1, 1, 0, 0, Blocks.BLUE_CONCRETE.defaultBlockState());
                fill(out, -1, 1, -1, 0, 1, 0, Blocks.WHITE_CONCRETE.defaultBlockState());
                out.add(new Piece(-1, 2, -1, Blocks.RED_STAINED_GLASS.defaultBlockState()));
                out.add(new Piece(0, 2, 0, Blocks.BLUE_STAINED_GLASS.defaultBlockState()));
                out.add(new Piece(2, 0, 2, Blocks.HAY_BLOCK.defaultBlockState()));
                out.add(new Piece(2, 1, 2, smoke));
            }
            case CONVOY -> {
                fill(out, -3, 0, -3, 1, 1, -2, Blocks.GREEN_CONCRETE.defaultBlockState());
                fill(out, -3, 0, 2, 1, 1, 3, Blocks.GREEN_CONCRETE.defaultBlockState());
                fill(out, -2, 2, -3, 1, 2, -2, Blocks.GRAY_WOOL.defaultBlockState());
                out.add(new Piece(3, 0, 0, Blocks.HAY_BLOCK.defaultBlockState()));
                out.add(new Piece(3, 1, 0, smoke));
            }
        }
        return out;
    }

    private static void fill(List<Piece> out, int x0, int y0, int z0, int x1, int y1, int z1, BlockState s) {
        for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) {
            out.add(new Piece(x, y, z, s));
        }
    }
}
