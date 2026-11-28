package com.wasteline.registry;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;

import com.wasteline.WastelineMod;
import com.wasteline.medical.MedicalState;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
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

    /**
     * What a medical item does when used on yourself (hold use) or on another survivor (use on them).
     * Every field is optional; see data/wasteline/data_maps/item/medical_use.json.
     */
    public record MedicalUse(Optional<MedicalState.Dressing> dressing, boolean disinfect, boolean splint,
                             Optional<Identifier> medication, int medicationSeconds, int painkillerSeconds,
                             float shock, float stamina, float blood, float water, boolean wake,
                             boolean requiresIvKit, boolean bloodTest, boolean drawBlood, boolean transfuse) {
        public static final Codec<MedicalUse> CODEC = RecordCodecBuilder.create(i -> i.group(
                MedicalState.Dressing.CODEC.optionalFieldOf("dressing").forGetter(MedicalUse::dressing),
                Codec.BOOL.optionalFieldOf("disinfect", false).forGetter(MedicalUse::disinfect),
                Codec.BOOL.optionalFieldOf("splint", false).forGetter(MedicalUse::splint),
                Identifier.CODEC.optionalFieldOf("medication").forGetter(MedicalUse::medication),
                Codec.INT.optionalFieldOf("medication_seconds", 0).forGetter(MedicalUse::medicationSeconds),
                Codec.INT.optionalFieldOf("painkiller_seconds", 0).forGetter(MedicalUse::painkillerSeconds),
                Codec.FLOAT.optionalFieldOf("shock", 0f).forGetter(MedicalUse::shock),
                Codec.FLOAT.optionalFieldOf("stamina", 0f).forGetter(MedicalUse::stamina),
                Codec.FLOAT.optionalFieldOf("blood", 0f).forGetter(MedicalUse::blood),
                Codec.FLOAT.optionalFieldOf("water", 0f).forGetter(MedicalUse::water),
                Codec.BOOL.optionalFieldOf("wake", false).forGetter(MedicalUse::wake),
                Codec.BOOL.optionalFieldOf("requires_iv_kit", false).forGetter(MedicalUse::requiresIvKit),
                Codec.BOOL.optionalFieldOf("blood_test", false).forGetter(MedicalUse::bloodTest),
                Codec.BOOL.optionalFieldOf("draw_blood", false).forGetter(MedicalUse::drawBlood),
                Codec.BOOL.optionalFieldOf("transfuse", false).forGetter(MedicalUse::transfuse)
        ).apply(i, MedicalUse::new));
    }

    /** A chance to catch a disease when eating or drinking an item. */
    public record Exposure(Identifier disease, float chance) {
        public static final Codec<Exposure> CODEC = RecordCodecBuilder.create(i -> i.group(
                Identifier.CODEC.fieldOf("disease").forGetter(Exposure::disease),
                Codec.floatRange(0f, 1f).fieldOf("chance").forGetter(Exposure::chance)
        ).apply(i, Exposure::new));
    }

    public static final DataMapType<Item, MedicalUse> MEDICAL_USE = DataMapType
            .builder(WastelineMod.id("medical_use"), Registries.ITEM, MedicalUse.CODEC)
            .synced(MedicalUse.CODEC, false) // the client must know, to not also "eat" the item when used on someone
            .build();

    public static final DataMapType<Item, List<Exposure>> DISEASE_EXPOSURE = DataMapType
            .builder(WastelineMod.id("disease_exposure"), Registries.ITEM, Exposure.CODEC.listOf())
            .build();

    private WastelineDataMaps() {
    }

    @SubscribeEvent
    static void register(RegisterDataMapTypesEvent event) {
        event.register(NUTRITION);
        event.register(ITEM_WEIGHT);
        event.register(MEDICAL_USE);
        event.register(DISEASE_EXPOSURE);
    }
}
