package com.wasteline.scarcity;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.wasteline.WastelineMod;

import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStackTemplate;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;

/**
 * The Scarcity Engine's datapack data, reloaded with /reload or /wasteline economy reload:
 * <ul>
 *   <li>{@code data/<ns>/wasteline/scarcity/items/*.json} — arrays of {@link LootType}</li>
 *   <li>{@code data/<ns>/wasteline/scarcity/zones/*.json} — arrays of {@link Zone} (tier overrides)</li>
 *   <li>{@code data/<ns>/wasteline/scarcity/starter_kits/*.json} — a {@link StarterKit} each; one is picked at random</li>
 *   <li>{@code data/<ns>/wasteline/scarcity/starter_kits_tacz/*.json} — kits used instead when TaCZ is installed</li>
 * </ul>
 */
@EventBusSubscriber(modid = WastelineMod.MOD_ID)
public final class ScarcityData {

    /** How much of one item the world should hold, where it spawns, and how fast it comes back. */
    public record LootType(ItemStackTemplate item, int nominal, int min, int lifetimeSeconds, int restockSeconds,
                           List<String> usage, List<Integer> tiers, int quantityMin, int quantityMax) {
        public static final Codec<LootType> CODEC = RecordCodecBuilder.create(i -> i.group(
                ItemStackTemplate.CODEC.fieldOf("item").forGetter(LootType::item),
                Codec.intRange(0, 100_000).fieldOf("nominal").forGetter(LootType::nominal),
                Codec.intRange(0, 100_000).optionalFieldOf("min", 0).forGetter(LootType::min),
                Codec.intRange(1, 10_000_000).optionalFieldOf("lifetime_seconds", 3600).forGetter(LootType::lifetimeSeconds),
                Codec.intRange(0, 10_000_000).optionalFieldOf("restock_seconds", 600).forGetter(LootType::restockSeconds),
                Codec.STRING.listOf().fieldOf("usage").forGetter(LootType::usage),
                Codec.intRange(1, 10).listOf().optionalFieldOf("tiers", List.of(1, 2, 3, 4)).forGetter(LootType::tiers),
                Codec.intRange(1, 99).optionalFieldOf("quantity_min", 1).forGetter(LootType::quantityMin),
                Codec.intRange(1, 99).optionalFieldOf("quantity_max", 1).forGetter(LootType::quantityMax)
        ).apply(i, LootType::new));
    }

    /** A circle of the map with a fixed loot tier (overrides the distance rings). */
    public record Zone(int tier, int x, int z, int radius) {
        public static final Codec<Zone> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(1, 10).fieldOf("tier").forGetter(Zone::tier),
                Codec.INT.fieldOf("x").forGetter(Zone::x),
                Codec.INT.fieldOf("z").forGetter(Zone::z),
                Codec.intRange(1, 1_000_000).fieldOf("radius").forGetter(Zone::radius)
        ).apply(i, Zone::new));
    }

    /** Items a fresh survivor washes up with. */
    public record StarterKit(List<ItemStackTemplate> items) {
        public static final Codec<StarterKit> CODEC = RecordCodecBuilder.create(i -> i.group(
                ItemStackTemplate.CODEC.listOf().fieldOf("items").forGetter(StarterKit::items)
        ).apply(i, StarterKit::new));
    }

    private static volatile Map<Identifier, LootType> lootTypes = Map.of();
    private static volatile Map<Identifier, LootType> baseTypes = Map.of();
    private static volatile Map<Identifier, LootType> optionalTypes = Map.of();
    private static volatile List<Zone> zones = List.of();
    private static volatile List<StarterKit> starterKits = List.of();
    private static volatile List<StarterKit> taczStarterKits = List.of();

    private ScarcityData() {
    }

    public static Map<Identifier, LootType> lootTypes() { return lootTypes; }
    public static List<Zone> zones() { return zones; }
    /** Starter kits; when TaCZ is installed, the kits from {@code starter_kits_tacz/} (with a pistol) replace the plain ones. */
    public static List<StarterKit> starterKits() { return taczStarterKits.isEmpty() ? starterKits : taczStarterKits; }

    /** For GameTests: replace the loot table with known entries. */
    public static void setLootTypesForTest(Map<Identifier, LootType> types) { lootTypes = Map.copyOf(types); }

    @SubscribeEvent
    static void addListeners(AddServerReloadListenersEvent event) {
        event.addListener(WastelineMod.id("scarcity_items"),
                new Loader<>(LootType.CODEC.listOf(), "wasteline/scarcity/items", map -> {
                    baseTypes = keyed(map);
                    merge();
                }));
        // Loot for the optional TaCZ gun mod: only read when TaCZ is installed (its items exist only then).
        event.addListener(WastelineMod.id("scarcity_items_tacz"),
                new Loader<>(LootType.CODEC.listOf(), "wasteline/scarcity/items_tacz", map -> {
                    optionalTypes = keyed(map);
                    merge();
                }, com.wasteline.compat.tacz.TaczCompat::present));
        event.addListener(WastelineMod.id("scarcity_zones"),
                new Loader<>(Zone.CODEC.listOf(), "wasteline/scarcity/zones", map -> {
                    List<Zone> out = new ArrayList<>();
                    map.values().forEach(out::addAll);
                    zones = List.copyOf(out);
                }));
        event.addListener(WastelineMod.id("scarcity_starter_kits"),
                new Loader<>(StarterKit.CODEC, "wasteline/scarcity/starter_kits", map -> starterKits = List.copyOf(map.values())));
        // Starter kits with a TaCZ pistol: only read when TaCZ is installed.
        event.addListener(WastelineMod.id("scarcity_starter_kits_tacz"),
                new Loader<>(StarterKit.CODEC, "wasteline/scarcity/starter_kits_tacz",
                        map -> taczStarterKits = List.copyOf(map.values()), com.wasteline.compat.tacz.TaczCompat::present));
    }

    /** Keys each loot type by its item id (e.g. wasteline:bandage); repeats of an item get "_2", "_3"... */
    private static Map<Identifier, LootType> keyed(Map<Identifier, List<LootType>> files) {
        Map<Identifier, LootType> out = new LinkedHashMap<>();
        files.forEach((file, list) -> {
            for (LootType t : list) {
                Identifier base = Identifier.parse(t.item().typeHolder().getRegisteredName());
                Identifier key = base;
                for (int n = 2; out.containsKey(key); n++) {
                    key = Identifier.fromNamespaceAndPath(base.getNamespace(), base.getPath() + "_" + n);
                }
                out.put(key, t);
            }
        });
        return out;
    }

    private static void merge() {
        Map<Identifier, LootType> all = new LinkedHashMap<>(baseTypes);
        optionalTypes.forEach(all::putIfAbsent);
        lootTypes = Map.copyOf(all);
        WastelineMod.LOGGER.info("Scarcity Engine: {} loot types", all.size());
    }

    /** Decodes every JSON file in a folder, then hands the results over. */
    private static final class Loader<T> extends SimpleJsonResourceReloadListener<T> {
        private final java.util.function.Consumer<Map<Identifier, T>> sink;
        private final java.util.function.BooleanSupplier enabled;

        Loader(Codec<T> codec, String folder, java.util.function.Consumer<Map<Identifier, T>> sink) {
            this(codec, folder, sink, () -> true);
        }

        Loader(Codec<T> codec, String folder, java.util.function.Consumer<Map<Identifier, T>> sink,
               java.util.function.BooleanSupplier enabled) {
            super(codec, FileToIdConverter.json(folder));
            this.sink = sink;
            this.enabled = enabled;
        }

        @Override
        protected Map<Identifier, T> prepare(ResourceManager manager, ProfilerFiller profiler) {
            return enabled.getAsBoolean() ? super.prepare(manager, profiler) : new java.util.HashMap<>();
        }

        @Override
        protected void apply(Map<Identifier, T> data, ResourceManager manager, ProfilerFiller profiler) {
            sink.accept(data);
        }
    }
}
