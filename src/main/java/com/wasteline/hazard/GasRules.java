package com.wasteline.hazard;

import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.wasteline.registry.WastelineItems;

import net.minecraft.world.item.ItemStack;

/** Pure gas rules: zone phases, the six-piece protective kit, and filter wear. */
public final class GasRules {

    public enum Phase { WARNING, ACTIVE, ENDED }

    /**
     * A circle of gas. Static zones last forever ({@code endsAt = Long.MAX_VALUE}); dynamic ones
     * have a flare-warning phase before {@code startsAt} and clear at {@code endsAt}.
     */
    public record Zone(int x, int z, int radius, long startsAt, long endsAt) {
        public static final Codec<Zone> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("x").forGetter(Zone::x),
                Codec.INT.fieldOf("z").forGetter(Zone::z),
                Codec.intRange(1, 100_000).fieldOf("radius").forGetter(Zone::radius),
                Codec.LONG.optionalFieldOf("starts_at", Long.MIN_VALUE).forGetter(Zone::startsAt),
                Codec.LONG.optionalFieldOf("ends_at", Long.MAX_VALUE).forGetter(Zone::endsAt)
        ).apply(i, Zone::new));

        public Phase phase(long now) {
            if (now >= endsAt) return Phase.ENDED;
            return now < startsAt ? Phase.WARNING : Phase.ACTIVE;
        }

        public boolean contains(double px, double pz) {
            double dx = px - x, dz = pz - z;
            return dx * dx + dz * dz <= (double) radius * radius;
        }
    }

    private GasRules() {
    }

    /** True if any zone is active at this position now. */
    public static boolean inGas(List<Zone> zones, double x, double z, long now) {
        for (Zone zone : zones) {
            if (zone.phase(now) == Phase.ACTIVE && zone.contains(x, z)) {
                return true;
            }
        }
        return false;
    }

    /** Full protection: hood, jacket, pants, boots, gloves and a gas mask with filter life left. */
    public static boolean protectedBy(ItemStack head, ItemStack chest, ItemStack legs, ItemStack feet,
                                      ItemStack gloves, ItemStack mask) {
        return head.is(WastelineItems.NBC_HOOD.get()) && chest.is(WastelineItems.NBC_JACKET.get())
                && legs.is(WastelineItems.NBC_PANTS.get()) && feet.is(WastelineItems.NBC_BOOTS.get())
                && gloves.is(WastelineItems.NBC_GLOVES.get()) && mask.is(WastelineItems.GAS_MASK.get())
                && filterLife(mask) > 0f;
    }

    public static float filterLife(ItemStack mask) {
        return mask.getOrDefault(WastelineItems.FILTER_LIFE.get(), 0f);
    }

    /** Uses up filter life; returns what is left. */
    public static float wearFilter(ItemStack mask, float amount) {
        float left = Math.max(0f, filterLife(mask) - amount);
        mask.set(WastelineItems.FILTER_LIFE.get(), left);
        return left;
    }
}
