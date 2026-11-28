package com.wasteline.infected;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.wasteline.WastelineMod;
import com.wasteline.config.WastelineConfig;
import com.wasteline.registry.WastelineDataMaps;
import com.wasteline.registry.WastelineEntities;
import com.wasteline.scarcity.ScarcityEvents;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.VanillaGameEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Hearing, spawning infected around survivors, quieting vanilla monsters, and hostile wildlife. */
@EventBusSubscriber(modid = WastelineMod.MOD_ID)
public final class InfectedEvents {
    private InfectedEvents() {
    }

    // ------------------------------------------------------------ hearing

    /** How far a game event caused by a survivor carries, in blocks (0 = silent). */
    public static double noiseRadius(Holder<GameEvent> event, @Nullable Player cause) {
        if (event.is(GameEvent.STEP)) {
            if (cause == null || cause.isCrouching() || cause.isShiftKeyDown()) {
                return 0;
            }
            return (cause.isSprinting() ? WastelineConfig.SPRINT_NOISE.get() : WastelineConfig.WALK_NOISE.get())
                    * WastelineConfig.NOISE_MULTIPLIER.get();
        }
        WastelineDataMaps.Noise n = event.getData(WastelineDataMaps.NOISE);
        return n == null ? 0 : n.radius() * WastelineConfig.NOISE_MULTIPLIER.get();
    }

    @SubscribeEvent
    static void onGameEvent(VanillaGameEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        Player cause = event.getCause() instanceof Player p ? p : null;
        boolean explosion = event.getVanillaEvent().is(GameEvent.EXPLODE);
        if (cause == null && !explosion) {
            return; // other mobs' noises don't stir the infected
        }
        if (cause != null && (cause.isCreative() || cause.isSpectator())) {
            return;
        }
        if (event.getVanillaEvent().is(GameEvent.STEP) && cause != null && cause.tickCount % 10 != 0) {
            return; // footsteps are frequent; sample them
        }
        double radius = noiseRadius(event.getVanillaEvent(), cause);
        if (radius > 0) {
            Infected.alertNear(level, BlockPos.containing(event.getEventPosition()), radius);
        }
    }

    // ------------------------------------------------------------ spawning

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator() || player.isCreative()
                || player.level().dimension() != Level.OVERWORLD) {
            return;
        }
        ServerLevel level = player.level();
        if (WastelineConfig.INFECTED_SPAWNING.get() && player.tickCount % WastelineConfig.INFECTED_SPAWN_INTERVAL.get() == 0) {
            spawnInfectedNear(level, player);
        }
        if (player.tickCount % 1200 == 600) {
            spawnWildlifeNear(level, player);
        }
    }

    static void spawnInfectedNear(ServerLevel level, ServerPlayer player) {
        int tier = Math.clamp(ScarcityEvents.tierAt(level, player.blockPosition()), 1, 4);
        int cap = capFor(tier);
        int near = level.getEntitiesOfClass(Infected.class, new AABB(player.blockPosition()).inflate(64), Infected::isAlive).size();
        if (near >= cap) {
            return;
        }
        InfectedKind kind = pickKind(tier, player.getRandom());
        BlockPos pos = surfaceSpotAround(level, player.blockPosition(), player.getRandom());
        if (kind != null && pos != null) {
            spawn(level, WastelineEntities.infected(kind), pos);
        }
    }

    static void spawnWildlifeNear(ServerLevel level, ServerPlayer player) {
        var biome = level.getBiome(player.blockPosition());
        if (!biome.is(BiomeTags.IS_FOREST) && !biome.is(BiomeTags.IS_TAIGA)) {
            return;
        }
        RandomSource r = player.getRandom();
        if (r.nextDouble() < WastelineConfig.BEAR_CHANCE_PER_MINUTE.get()
                && level.getEntitiesOfClass(BrownBear.class, new AABB(player.blockPosition()).inflate(96)).isEmpty()) {
            BlockPos pos = surfaceSpotAround(level, player.blockPosition(), r);
            if (pos != null) {
                spawn(level, WastelineEntities.BROWN_BEAR.get(), pos);
            }
        }
        if (level.isDarkOutside() && r.nextDouble() < WastelineConfig.WOLF_PACK_CHANCE_PER_MINUTE.get()) {
            BlockPos pos = surfaceSpotAround(level, player.blockPosition(), r);
            if (pos != null) {
                int size = 3 + r.nextInt(3);
                for (int i = 0; i < size; i++) {
                    spawn(level, EntityType.WOLF, pos.offset(r.nextInt(3) - 1, 0, r.nextInt(3) - 1));
                }
            }
        }
    }

    private static int capFor(int tier) {
        for (String s : WastelineConfig.INFECTED_CAP_BY_TIER.get()) {
            String[] p = s.split(":");
            if (p.length == 2 && p[0].trim().equals(String.valueOf(tier))) {
                try {
                    return Integer.parseInt(p[1].trim());
                } catch (NumberFormatException ignored) {
                    return 0;
                }
            }
        }
        return 0;
    }

    /** Weighted pick of an infected type for a tier, from the infectedWeights config. */
    public static @Nullable InfectedKind pickKind(int tier, RandomSource random) {
        List<? extends String> weights = WastelineConfig.INFECTED_WEIGHTS.get();
        int total = 0;
        int[] w = new int[weights.size()];
        InfectedKind[] k = new InfectedKind[weights.size()];
        for (int i = 0; i < weights.size(); i++) {
            String[] parts = weights.get(i).split(":");
            k[i] = parts.length == 2 ? InfectedKind.byId(parts[0].trim()) : null;
            String[] tiers = parts.length == 2 ? parts[1].split(",") : new String[0];
            try {
                w[i] = k[i] != null && tiers.length >= tier ? Math.max(0, Integer.parseInt(tiers[tier - 1].trim())) : 0;
            } catch (NumberFormatException e) {
                w[i] = 0;
            }
            total += w[i];
        }
        if (total <= 0) {
            return null;
        }
        int roll = random.nextInt(total);
        for (int i = 0; i < w.length; i++) {
            roll -= w[i];
            if (roll < 0) {
                return k[i];
            }
        }
        return null;
    }

    /** A standable surface spot 24-48 blocks away (config), or null. */
    static @Nullable BlockPos surfaceSpotAround(ServerLevel level, BlockPos center, RandomSource r) {
        int min = WastelineConfig.INFECTED_SPAWN_MIN_DISTANCE.get();
        int max = Math.max(min + 1, WastelineConfig.INFECTED_SPAWN_MAX_DISTANCE.get());
        for (int attempt = 0; attempt < 6; attempt++) {
            double angle = r.nextDouble() * Math.PI * 2;
            int dist = min + r.nextInt(max - min);
            int x = center.getX() + (int) (Math.cos(angle) * dist);
            int z = center.getZ() + (int) (Math.sin(angle) * dist);
            if (!level.isPositionEntityTicking(new BlockPos(x, center.getY(), z))) {
                continue;
            }
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos pos = new BlockPos(x, y, z);
            if (level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP)
                    && level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir()
                    && level.getFluidState(pos.below()).isEmpty()) {
                return pos;
            }
        }
        return null;
    }

    private static <T extends Mob> void spawn(ServerLevel level, EntityType<T> type, BlockPos pos) {
        T mob = type.create(level, EntitySpawnReason.NATURAL);
        if (mob == null) {
            return;
        }
        mob.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.getRandom().nextFloat() * 360f, 0f);
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.NATURAL, null);
        level.addFreshEntity(mob);
    }

    // ------------------------------------------------------------ vanilla monsters and wolves

    @SubscribeEvent
    static void onFinalizeSpawn(FinalizeSpawnEvent event) {
        Mob mob = event.getEntity();
        if (!WastelineConfig.DISABLE_VANILLA_HOSTILES.get() || mob instanceof Infected
                || mob.getType().getCategory() != MobCategory.MONSTER
                || mob.level().dimension() != Level.OVERWORLD) {
            return;
        }
        EntitySpawnReason r = event.getSpawnType();
        if (r == EntitySpawnReason.NATURAL || r == EntitySpawnReason.CHUNK_GENERATION || r == EntitySpawnReason.PATROL) {
            event.setSpawnCancelled(true);
        }
    }

    /** Wild wolves hunt survivors (tamed wolves don't). */
    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof Wolf wolf && !event.getLevel().isClientSide()
                && WastelineConfig.HOSTILE_WOLVES.get()) {
            wolf.targetSelector.addGoal(5, new NearestAttackableTargetGoal<>(wolf, Player.class, 10, true, false,
                    (target, level) -> !wolf.isTame() && target instanceof Player p && !p.isCreative() && !p.isSpectator()));
        }
    }
}
