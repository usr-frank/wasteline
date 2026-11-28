package com.wasteline.scarcity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.wasteline.scarcity.ScarcityData.LootType;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/**
 * The Scarcity Engine's per-tick work, kept away from Minecraft specifics so tests can drive it:
 * <ol>
 *   <li>check a slice of spawned loot: despawn what outlived its lifetime, forget what was picked up;</li>
 *   <li>spend a small budget of spawn-point checks on loot types that are below their nominal count
 *       and due a restock (immediately if below min), never near a player, never on an occupied
 *       point, only where the point's tier and usage match.</li>
 * </ol>
 */
public final class ScarcityEngine {

    /** What the engine needs from the world. */
    public interface LootWorld {
        long gameTime();
        RandomSource random();
        boolean isLoaded(BlockPos pos);
        boolean nearPlayer(BlockPos pos, int radius);
        int tier(BlockPos pos);
        /** Spawns loot; returns the entity id, or null if it could not be placed. */
        @Nullable UUID spawn(BlockPos pos, ItemStack stack, Identifier type, long expiresAt);
        /** Whether the entity still exists; only asked for loaded positions. */
        boolean exists(UUID entity, BlockPos pos);
        void discard(UUID entity, BlockPos pos);
    }

    /** Per-tick limits; {@code lootMultiplier} scales every loot type's nominal and minimum counts. */
    public record Budget(int spawnAttempts, int cleanupChecks, int maxSpawnsPerRestock, int exclusionRadius,
                         double lootMultiplier) {
        public int scaled(int count) {
            return (int) Math.ceil(count * lootMultiplier);
        }
    }

    /** What one tick did, for status and tests. */
    public record Report(int spawned, int despawned, int pickedUp, int attempts) {
    }

    private ScarcityEngine() {
    }

    public static Report tick(LootWorld world, LootLedger ledger, SpawnPoints points,
                              Map<Identifier, LootType> types, Budget budget) {
        int[] cleaned = cleanup(world, ledger, budget.cleanupChecks());
        int[] spawned = spawn(world, ledger, points, types, budget);
        return new Report(spawned[0], cleaned[0], cleaned[1], spawned[1]);
    }

    /** Returns {despawned, pickedUp}. */
    private static int[] cleanup(LootWorld world, LootLedger ledger, int checks) {
        int despawned = 0, picked = 0;
        List<LootLedger.Entry> entries = ledger.entries();
        long now = world.gameTime();
        for (int n = 0; n < checks && !entries.isEmpty(); n++) {
            if (ledger.cleanupCursor >= entries.size()) {
                ledger.cleanupCursor = 0;
            }
            int i = ledger.cleanupCursor;
            LootLedger.Entry e = entries.get(i);
            boolean loaded = world.isLoaded(e.pos());
            if (now >= e.expiresAt()) {
                if (loaded) {
                    world.discard(e.entity(), e.pos());
                }
                // Unloaded expired loot removes itself when its chunk loads (see ScarcityEvents).
                ledger.removeAt(i);
                despawned++;
            } else if (loaded && !world.exists(e.entity(), e.pos())) {
                ledger.removeAt(i);
                picked++;
            } else {
                ledger.cleanupCursor++;
            }
        }
        return new int[] {despawned, picked};
    }

    /** Returns {spawned, attempts}. */
    private static int[] spawn(LootWorld world, LootLedger ledger, SpawnPoints points,
                               Map<Identifier, LootType> types, Budget budget) {
        if (types.isEmpty() || points.size() == 0) {
            return new int[] {0, 0};
        }
        List<Identifier> ids = new ArrayList<>(types.keySet());
        long now = world.gameTime();
        int attempts = 0, spawned = 0;
        int typesTried = 0;
        while (attempts < budget.spawnAttempts() && typesTried < ids.size()) {
            if (ledger.typeCursor >= ids.size()) {
                ledger.typeCursor = 0;
            }
            Identifier id = ids.get(ledger.typeCursor);
            LootType t = types.get(id);
            int count = ledger.count(id);
            int nominal = budget.scaled(t.nominal());
            boolean due = count < budget.scaled(t.min())
                    || (count < nominal && now - ledger.lastRestock(id) >= t.restockSeconds() * 20L);
            if (!due) {
                ledger.typeCursor++;
                typesTried++;
                continue;
            }
            int want = Math.min(budget.maxSpawnsPerRestock(), nominal - count);
            int done = 0;
            while (done < want && attempts < budget.spawnAttempts()) {
                attempts++;
                BlockPos pos = pickPoint(world, points, t);
                if (pos == null || ledger.occupied(pos) || !world.isLoaded(pos)
                        || world.nearPlayer(pos, budget.exclusionRadius()) || !t.tiers().contains(world.tier(pos))) {
                    continue;
                }
                int qty = t.quantityMin() + world.random().nextInt(Math.max(1, t.quantityMax() - t.quantityMin() + 1));
                long expires = now + t.lifetimeSeconds() * 20L;
                ItemStack stack = t.item().create();
                stack.setCount(Math.min(qty, stack.getMaxStackSize()));
                UUID entity = world.spawn(pos, stack, id, expires);
                if (entity != null) {
                    ledger.add(new LootLedger.Entry(entity, id, pos, expires));
                    done++;
                    spawned++;
                }
            }
            if (done >= want || ledger.count(id) >= nominal) {
                ledger.setLastRestock(id, now);
            }
            // Always move on (round-robin), so a type with no free spot can never starve the others.
            ledger.typeCursor++;
            typesTried++;
        }
        return new int[] {spawned, attempts};
    }

    private static @Nullable BlockPos pickPoint(LootWorld world, SpawnPoints points, LootType t) {
        if (t.usage().isEmpty()) {
            return null;
        }
        String usage = t.usage().get(world.random().nextInt(t.usage().size()));
        List<SpawnPoints.Point> candidates = points.withUsage(usage);
        if (candidates.isEmpty()) {
            return null;
        }
        return candidates.get(world.random().nextInt(candidates.size())).pos();
    }
}
