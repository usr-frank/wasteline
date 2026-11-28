package com.wasteline.scarcity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.wasteline.WastelineMod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * The Scarcity Engine's books: every piece of loot it has put on the ground (until picked
 * up or despawned), and when each loot type was last restocked. Counts per type come from here.
 */
public final class LootLedger extends SavedData {

    public record Entry(UUID entity, Identifier type, BlockPos pos, long expiresAt) {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("entity").forGetter(Entry::entity),
                Identifier.CODEC.fieldOf("type").forGetter(Entry::type),
                BlockPos.CODEC.fieldOf("pos").forGetter(Entry::pos),
                Codec.LONG.fieldOf("expires_at").forGetter(Entry::expiresAt)
        ).apply(i, Entry::new));
    }

    private final List<Entry> entries = new ArrayList<>();
    private final Map<Identifier, Long> lastRestock = new HashMap<>();
    // Derived.
    private final Map<Identifier, Integer> counts = new HashMap<>();
    private final Set<BlockPos> occupied = new HashSet<>();
    // Work cursors (not saved).
    int cleanupCursor;
    int typeCursor;

    public LootLedger() {
    }

    private LootLedger(List<Entry> loaded, Map<Identifier, Long> restock) {
        loaded.forEach(this::track);
        lastRestock.putAll(restock);
    }

    private static final Codec<LootLedger> CODEC = RecordCodecBuilder.create(i -> i.group(
            Entry.CODEC.listOf().optionalFieldOf("entries", List.of()).forGetter(l -> l.entries),
            Codec.unboundedMap(Identifier.CODEC, Codec.LONG).optionalFieldOf("last_restock", Map.of()).forGetter(l -> l.lastRestock)
    ).apply(i, LootLedger::new));

    public static final SavedDataType<LootLedger> TYPE =
            new SavedDataType<>(WastelineMod.id("loot_ledger"), LootLedger::new, CODEC);

    public static LootLedger get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    private void track(Entry e) {
        entries.add(e);
        counts.merge(e.type(), 1, Integer::sum);
        occupied.add(e.pos());
    }

    void add(Entry e) {
        track(e);
        setDirty();
    }

    /** Removes the entry at {@code index}; the caller iterates carefully. */
    void removeAt(int index) {
        Entry e = entries.remove(index);
        counts.merge(e.type(), -1, Integer::sum);
        occupied.remove(e.pos());
        setDirty();
    }

    public int count(Identifier type) { return counts.getOrDefault(type, 0); }
    public int total() { return entries.size(); }
    public boolean occupied(BlockPos pos) { return occupied.contains(pos); }
    List<Entry> entries() { return entries; }
    long lastRestock(Identifier type) { return lastRestock.getOrDefault(type, Long.MIN_VALUE / 2); }
    void setLastRestock(Identifier type, long time) { lastRestock.put(type, time); setDirty(); }
    public void setLastRestockForTest(Identifier type, long time) { setLastRestock(type, time); }

    /** Forgets everything (for /wasteline economy wipe and tests). */
    public void clear() {
        entries.clear();
        counts.clear();
        occupied.clear();
        lastRestock.clear();
        setDirty();
    }
}
