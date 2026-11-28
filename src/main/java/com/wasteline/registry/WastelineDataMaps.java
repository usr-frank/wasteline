package com.wasteline.registry;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;

import com.wasteline.WastelineMod;
import com.wasteline.food.FoodState;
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

    /**
     * A wearable piece: insulation (warmth it adds, 0-1 of "fully dressed"), waterproof (share of rain
     * it keeps out, 0-1) and cargo (backpack slots, multiple of 9).
     */
    public record Clothing(float insulation, float waterproof, int cargo) {
        public static final Codec<Clothing> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.floatRange(0f, 1f).optionalFieldOf("insulation", 0f).forGetter(Clothing::insulation),
                Codec.floatRange(0f, 1f).optionalFieldOf("waterproof", 0f).forGetter(Clothing::waterproof),
                Codec.intRange(0, 54).optionalFieldOf("cargo", 0).forGetter(Clothing::cargo)
        ).apply(i, Clothing::new));
    }

    /** Food that rots: what state the item is in, and how long it keeps before rotting. */
    public record Perishable(FoodState.Kind kind, int shelfLifeSeconds) {
        public static final Codec<Perishable> CODEC = RecordCodecBuilder.create(i -> i.group(
                FoodState.Kind.CODEC.fieldOf("kind").forGetter(Perishable::kind),
                Codec.intRange(1, 100_000_000).fieldOf("shelf_life_seconds").forGetter(Perishable::shelfLifeSeconds)
        ).apply(i, Perishable::new));
    }

    /** A repair kit: what it can fix ("clothing", "blades" or "any"), how much per use, and the most it restores to. */
    public record RepairKit(String target, int amount, int cap) {
        public static final Codec<RepairKit> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("target").forGetter(RepairKit::target),
                Codec.intRange(1, 100).fieldOf("amount").forGetter(RepairKit::amount),
                Codec.intRange(1, 100).optionalFieldOf("cap", 100).forGetter(RepairKit::cap)
        ).apply(i, RepairKit::new));
    }

    public static final DataMapType<Item, RepairKit> REPAIR_KIT = DataMapType
            .builder(WastelineMod.id("repair_kit"), Registries.ITEM, RepairKit.CODEC)
            .build();

    /** A block that marks a loot spawn point (one block above it) with these usages, e.g. beds = town. */
    public record LootPoint(List<String> usage) {
        public static final Codec<LootPoint> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.listOf().fieldOf("usage").forGetter(LootPoint::usage)
        ).apply(i, LootPoint::new));
    }

    public static final DataMapType<net.minecraft.world.level.block.Block, LootPoint> LOOT_POINT = DataMapType
            .builder(WastelineMod.id("loot_point"), Registries.BLOCK, LootPoint.CODEC)
            .build();

    /** Stats for an infected type: health, armor, attack damage, movement speed and sight (range multiplier). */
    public record InfectedStats(double health, double armor, double damage, double speed, double sight) {
        public static final InfectedStats DEFAULT = new InfectedStats(20, 2, 3, 0.25, 1.0);
        public static final Codec<InfectedStats> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.doubleRange(1, 1024).fieldOf("health").forGetter(InfectedStats::health),
                Codec.doubleRange(0, 30).optionalFieldOf("armor", 0.0).forGetter(InfectedStats::armor),
                Codec.doubleRange(0, 100).fieldOf("damage").forGetter(InfectedStats::damage),
                Codec.doubleRange(0, 1).fieldOf("speed").forGetter(InfectedStats::speed),
                Codec.doubleRange(0, 4).optionalFieldOf("sight", 1.0).forGetter(InfectedStats::sight)
        ).apply(i, InfectedStats::new));
    }

    public static final DataMapType<net.minecraft.world.entity.EntityType<?>, InfectedStats> INFECTED_STATS = DataMapType
            .builder(WastelineMod.id("infected_stats"), Registries.ENTITY_TYPE, InfectedStats.CODEC)
            .build();

    /** How far (blocks) a game event can be heard by infected, e.g. breaking a block or an explosion. */
    public record Noise(double radius) {
        public static final Codec<Noise> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.doubleRange(0, 512).fieldOf("radius").forGetter(Noise::radius)
        ).apply(i, Noise::new));
    }

    public static final DataMapType<net.minecraft.world.level.gameevent.GameEvent, Noise> NOISE = DataMapType
            .builder(WastelineMod.id("noise"), Registries.GAME_EVENT, Noise.CODEC)
            .build();

    public static final DataMapType<Item, Clothing> CLOTHING = DataMapType
            .builder(WastelineMod.id("clothing"), Registries.ITEM, Clothing.CODEC)
            .synced(Clothing.CODEC, false) // tooltips show warmth on the client
            .build();

    public static final DataMapType<Item, Perishable> PERISHABLE = DataMapType
            .builder(WastelineMod.id("perishable"), Registries.ITEM, Perishable.CODEC)
            .synced(Perishable.CODEC, false) // tooltips show freshness on the client
            .build();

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
        event.register(CLOTHING);
        event.register(PERISHABLE);
        event.register(REPAIR_KIT);
        event.register(LOOT_POINT);
        event.register(INFECTED_STATS);
        event.register(NOISE);
    }
}
