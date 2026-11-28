package com.wasteline.registry;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.wasteline.WastelineMod;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/**
 * Datapack-driven item properties. Files live in
 * {@code data/<namespace>/data_maps/item/<name>.json} as {@code {"values": {"<item or #tag>": {...}}}}.
 */
@EventBusSubscriber(modid = WastelineMod.MOD_ID)
public final class WastelineDataMaps {

    /** What eating or drinking an item gives. Unlisted foods fall back to a formula (see config). */
    public record Nutrition(float energy, float water, float volume) {
        public static final Codec<Nutrition> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.FLOAT.optionalFieldOf("energy", 0f).forGetter(Nutrition::energy),
                Codec.FLOAT.optionalFieldOf("water", 0f).forGetter(Nutrition::water),
                Codec.FLOAT.optionalFieldOf("volume", 0f).forGetter(Nutrition::volume)
        ).apply(i, Nutrition::new));
    }

    /** Weight of one item, in grams. Unlisted items use stamina.defaultItemGrams. */
    public record ItemWeight(int grams) {
        public static final Codec<ItemWeight> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(0, 1_000_000).fieldOf("grams").forGetter(ItemWeight::grams)
        ).apply(i, ItemWeight::new));
    }

    public static final DataMapType<Item, Nutrition> NUTRITION = DataMapType
            .builder(WastelineMod.id("nutrition"), Registries.ITEM, Nutrition.CODEC)
            .build();

    public static final DataMapType<Item, ItemWeight> ITEM_WEIGHT = DataMapType
            .builder(WastelineMod.id("item_weight"), Registries.ITEM, ItemWeight.CODEC)
            .build();

    private WastelineDataMaps() {
    }

    @SubscribeEvent
    static void register(RegisterDataMapTypesEvent event) {
        event.register(NUTRITION);
        event.register(ITEM_WEIGHT);
    }
}
