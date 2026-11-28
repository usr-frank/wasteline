package com.wasteline.base;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.wasteline.WastelineMod;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Everything survivors built or stored, and every raised flag: so untended bases and stashes
 * decay. A part survives while it is touched now and then, or while a flag within the territory
 * radius has been raised recently.
 */
public final class BaseLedger extends SavedData {

    public enum Kind implements StringRepresentable {
        PART, STORAGE, FLAG;
        public static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);
        @Override public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    /** A tracked position: what it is and when it was last touched (built, used, opened, raised). */
    public record Entry(BlockPos pos, Kind kind, long lastTouched) {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(Entry::pos),
                Kind.CODEC.fieldOf("kind").forGetter(Entry::kind),
                Codec.LONG.fieldOf("last_touched").forGetter(Entry::lastTouched)
        ).apply(i, Entry::new));
    }

    /** Lifetimes in ticks. */
    public record Lifetimes(long part, long storage, long flag, int territoryRadius) {
    }

    private final Map<BlockPos, Entry> entries = new HashMap<>();
    private final List<BlockPos> order = new ArrayList<>();
    private int cursor;

    public BaseLedger() {
    }

    private BaseLedger(List<Entry> loaded) {
        loaded.forEach(e -> {
            entries.put(e.pos(), e);
            order.add(e.pos());
        });
    }

    private static final Codec<BaseLedger> CODEC = RecordCodecBuilder.create(i -> i.group(
            Entry.CODEC.listOf().optionalFieldOf("entries", List.of()).forGetter(l -> new ArrayList<>(l.entries.values()))
    ).apply(i, BaseLedger::new));

    public static final SavedDataType<BaseLedger> TYPE =
            new SavedDataType<>(WastelineMod.id("base_ledger"), BaseLedger::new, CODEC);

    public static BaseLedger get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    /** Starts tracking (or refreshes) a position. */
    public void touch(BlockPos pos, Kind kind, long now) {
        BlockPos p = pos.immutable();
        if (entries.put(p, new Entry(p, kind, now)) == null) {
            order.add(p);
        }
        setDirty();
    }

    /** Refreshes a tracked position, if it is tracked. */
    public void touchIfTracked(BlockPos pos, long now) {
        Entry e = entries.get(pos);
        if (e != null) {
            entries.put(pos, new Entry(pos, e.kind(), now));
            setDirty();
        }
    }

    public void forget(BlockPos pos) {
        if (entries.remove(pos) != null) {
            order.remove(pos);
            setDirty();
        }
    }

    public Entry get(BlockPos pos) { return entries.get(pos); }
    public int size() { return entries.size(); }

    /** Whether a recently raised flag protects {@code pos}. */
    public boolean protectedByFlag(BlockPos pos, long now, Lifetimes l) {
        long r2 = (long) l.territoryRadius() * l.territoryRadius();
        for (Entry e : entries.values()) {
            if (e.kind() == Kind.FLAG && now - e.lastTouched() <= l.flag() && e.pos().distSqr(pos) <= r2) {
                return true;
            }
        }
        return false;
    }

    /** Whether an entry has decayed: untouched past its lifetime and not protected by a flag. */
    public boolean decayed(Entry e, long now, Lifetimes l) {
        long lifetime = switch (e.kind()) {
            case PART -> l.part();
            case FLAG -> l.flag() + l.part(); // the pole outlasts its own protection
            case STORAGE -> l.storage();
        };
        if (lifetime <= 0 || now - e.lastTouched() <= lifetime) {
            return false;
        }
        return e.kind() == Kind.FLAG || !protectedByFlag(e.pos(), now, l);
    }

    /** The next {@code count} entries, round-robin, for spreading decay checks over ticks. */
    public List<Entry> nextBatch(int count) {
        List<Entry> out = new ArrayList<>();
        for (int i = 0; i < count && !order.isEmpty(); i++) {
            if (cursor >= order.size()) {
                cursor = 0;
            }
            Entry e = entries.get(order.get(cursor++));
            if (e != null) {
                out.add(e);
            }
        }
        return out;
    }
}
