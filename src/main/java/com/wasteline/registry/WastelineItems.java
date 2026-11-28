package com.wasteline.registry;

import java.util.function.UnaryOperator;

import com.wasteline.WastelineMod;
import com.mojang.serialization.Codec;
import com.wasteline.food.FoodState;
import com.wasteline.medical.BloodType;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.core.component.DataComponents;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * WASTELINE items. Medical items are plain items with a "consumable" use time;
 * what they actually do lives in the {@code wasteline:medical_use} data map.
 */
public final class WastelineItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(WastelineMod.MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, WastelineMod.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, WastelineMod.MOD_ID);

    /** Blood type held in a filled blood bag. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<BloodType>> BLOOD_TYPE =
            COMPONENTS.registerComponentType("blood_type", b -> b
                    .persistent(BloodType.CODEC)
                    .networkSynchronized(ByteBufCodecs.fromCodec(BloodType.CODEC)));

    /** Item condition, 0-100 (absent = 100). Five states: Pristine, Worn, Damaged, Badly damaged, Ruined. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> CONDITION =
            COMPONENTS.registerComponentType("condition", b -> b
                    .persistent(Codec.intRange(0, 100))
                    .networkSynchronized(ByteBufCodecs.VAR_INT));
    /** Clothing wetness, 0 (dry) to 1 (drenched). Absent = dry. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Float>> WETNESS =
            COMPONENTS.registerComponentType("wetness", b -> b
                    .persistent(Codec.floatRange(0f, 1f))
                    .networkSynchronized(ByteBufCodecs.FLOAT));
    /** Freshness of perishable food. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<FoodState>> FOOD_STATE =
            COMPONENTS.registerComponentType("food_state", b -> b
                    .persistent(FoodState.CODEC)
                    .networkSynchronized(ByteBufCodecs.fromCodec(FoodState.CODEC)));
    /** Marks a water bottle as boiled or purified. Bottles without it are unsafe. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> WATER_SAFE =
            COMPONENTS.registerComponentType("water_safe", b -> b
                    .persistent(Codec.BOOL)
                    .networkSynchronized(ByteBufCodecs.BOOL));

    /** Gas mask filter life, 0-100 (absent = no filter). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Float>> FILTER_LIFE =
            COMPONENTS.registerComponentType("filter_life", b -> b
                    .persistent(Codec.floatRange(0f, 100f))
                    .networkSynchronized(ByteBufCodecs.FLOAT));

    /** Radio dial: 0 = off, otherwise the channel. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> RADIO_CHANNEL =
            COMPONENTS.registerComponentType("radio_channel", b -> b
                    .persistent(Codec.intRange(0, 99))
                    .networkSynchronized(ByteBufCodecs.VAR_INT));

    /** Litres of fuel in a jerrycan. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Float>> FUEL =
            COMPONENTS.registerComponentType("fuel", b -> b
                    .persistent(Codec.floatRange(0f, 1000f))
                    .networkSynchronized(ByteBufCodecs.FLOAT));

    // ----------------------------------------------------------- clothing (vanilla armor slots)
    public static final DeferredItem<Item> WOOL_BEANIE = clothing("wool_beanie", EquipmentSlot.HEAD);
    public static final DeferredItem<Item> FIELD_JACKET = clothing("field_jacket", EquipmentSlot.CHEST);
    public static final DeferredItem<Item> RAINCOAT = clothing("raincoat", EquipmentSlot.CHEST);
    public static final DeferredItem<Item> HOODIE = clothing("hoodie", EquipmentSlot.CHEST);
    public static final DeferredItem<Item> CARGO_PANTS = clothing("cargo_pants", EquipmentSlot.LEGS);
    public static final DeferredItem<Item> JEANS = clothing("jeans", EquipmentSlot.LEGS);
    public static final DeferredItem<Item> HIKING_BOOTS = clothing("hiking_boots", EquipmentSlot.FEET);
    public static final DeferredItem<Item> SNEAKERS = clothing("sneakers", EquipmentSlot.FEET);
    // ----------------------------------------------------------- clothing (Curios slots, see data/curios/tags/item)
    public static final DeferredItem<Item> WOOL_GLOVES = ITEMS.registerSimpleItem("wool_gloves", p -> p.stacksTo(1));
    public static final DeferredItem<Item> TACTICAL_VEST = ITEMS.registerSimpleItem("tactical_vest", p -> p.stacksTo(1));
    public static final DeferredItem<Item> LEATHER_BELT = ITEMS.registerSimpleItem("leather_belt", p -> p.stacksTo(1));
    public static final DeferredItem<Item> SMALL_BACKPACK = ITEMS.registerSimpleItem("small_backpack", p -> p.stacksTo(1));
    public static final DeferredItem<Item> HUNTING_BACKPACK = ITEMS.registerSimpleItem("hunting_backpack", p -> p.stacksTo(1));
    public static final DeferredItem<Item> SUNGLASSES = ITEMS.registerSimpleItem("sunglasses", p -> p.stacksTo(1));
    public static final DeferredItem<Item> BANDANA = ITEMS.registerSimpleItem("bandana", p -> p.stacksTo(1));
    // ----------------------------------------------------------- repair kits (item to repair goes in the off hand)
    public static final DeferredItem<Item> SEWING_KIT = kit("sewing_kit", 8);
    public static final DeferredItem<Item> DUCT_TAPE = kit("duct_tape", 6);
    public static final DeferredItem<Item> WHETSTONE = kit("whetstone", 16);
    public static final DeferredItem<Item> WEAPON_CLEANING_KIT = kit("weapon_cleaning_kit", 10);
    // ----------------------------------------------------------- base building (kits place the stage-0 block)
    public static final DeferredItem<net.minecraft.world.item.BlockItem> FENCE_KIT = ITEMS.registerItem("fence_kit",
            p -> new net.minecraft.world.item.BlockItem(WastelineBlocks.FENCE.get(), p), p -> p.stacksTo(4));
    public static final DeferredItem<net.minecraft.world.item.BlockItem> GATE_KIT = ITEMS.registerItem("gate_kit",
            p -> new net.minecraft.world.item.BlockItem(WastelineBlocks.GATE.get(), p), p -> p.stacksTo(4));
    public static final DeferredItem<net.minecraft.world.item.BlockItem> FLAGPOLE_KIT = ITEMS.registerItem("flagpole_kit",
            p -> new net.minecraft.world.item.BlockItem(WastelineBlocks.FLAGPOLE.get(), p), p -> p.stacksTo(1));
    public static final DeferredItem<Item> HAMMER = ITEMS.registerSimpleItem("hammer", p -> p.stacksTo(1).durability(128));
    public static final DeferredItem<Item> NAILS = ITEMS.registerSimpleItem("nails", p -> p.stacksTo(64));
    public static final DeferredItem<Item> FLAG = ITEMS.registerSimpleItem("flag", p -> p.stacksTo(1));
    public static final DeferredItem<Item> COMBINATION_LOCK = ITEMS.registerSimpleItem("combination_lock", p -> p.stacksTo(1));
    public static final DeferredItem<Item> CODE_LOCK = ITEMS.registerSimpleItem("code_lock", p -> p.stacksTo(1));
    // Raid tools: hold use while looking at a base part (sledgehammer) or a locked gate (hacksaw).
    public static final DeferredItem<Item> SLEDGEHAMMER = raidTool("sledgehammer", 20, 6f);
    public static final DeferredItem<Item> HACKSAW = raidTool("hacksaw", 8, 10f);

    // ----------------------------------------------------------- NBC protection (gas)
    public static final DeferredItem<Item> NBC_HOOD = clothing("nbc_hood", EquipmentSlot.HEAD);
    public static final DeferredItem<Item> NBC_JACKET = clothing("nbc_jacket", EquipmentSlot.CHEST);
    public static final DeferredItem<Item> NBC_PANTS = clothing("nbc_pants", EquipmentSlot.LEGS);
    public static final DeferredItem<Item> NBC_BOOTS = clothing("nbc_boots", EquipmentSlot.FEET);
    public static final DeferredItem<Item> NBC_GLOVES = ITEMS.registerSimpleItem("nbc_gloves", p -> p.stacksTo(1));
    public static final DeferredItem<Item> GAS_MASK = ITEMS.registerSimpleItem("gas_mask", p -> p.stacksTo(1));
    /** Hold use with the gas mask in the other hand to fit a fresh filter. */
    public static final DeferredItem<Item> GAS_FILTER = medical("gas_filter", 4, 2f, ItemUseAnimation.NONE, SoundEvents.ARMOR_EQUIP_LEATHER);
    public static final DeferredItem<Item> ANTIDOTE = medical("antidote_autoinjector", 4, 1f, ItemUseAnimation.BOW, SoundEvents.ARMOR_EQUIP_LEATHER);

    // ----------------------------------------------------------- vehicles
    public static final DeferredItem<Item> CAR_BATTERY = ITEMS.registerSimpleItem("car_battery", p -> p.stacksTo(1));
    public static final DeferredItem<Item> SPARK_PLUG = ITEMS.registerSimpleItem("spark_plug", p -> p.stacksTo(4));
    public static final DeferredItem<Item> RADIATOR = ITEMS.registerSimpleItem("radiator", p -> p.stacksTo(1));
    public static final DeferredItem<Item> CAR_WHEEL = ITEMS.registerSimpleItem("car_wheel", p -> p.stacksTo(4));
    public static final DeferredItem<Item> LUG_WRENCH = ITEMS.registerSimpleItem("lug_wrench", p -> p.stacksTo(1));
    public static final DeferredItem<Item> JERRYCAN = ITEMS.registerSimpleItem("jerrycan", p -> p.stacksTo(1));
    public static final DeferredItem<com.wasteline.vehicle.CarItem> CAR = ITEMS.registerItem("car", com.wasteline.vehicle.CarItem::new, p -> p.stacksTo(1));

    // ----------------------------------------------------------- navigation
    public static final DeferredItem<Item> FIELD_COMPASS = ITEMS.registerSimpleItem("field_compass", p -> p.stacksTo(1));
    public static final DeferredItem<Item> GPS = ITEMS.registerSimpleItem("gps", p -> p.stacksTo(1));
    public static final DeferredItem<com.wasteline.navigation.RadioItem> RADIO = ITEMS.registerItem("radio",
            com.wasteline.navigation.RadioItem::new, p -> p.stacksTo(1));

    // ----------------------------------------------------------- water
    public static final DeferredItem<Item> CHLORINE_TABLETS = medical("chlorine_tablets", 8, 1f, ItemUseAnimation.NONE, SoundEvents.GENERIC_DRINK);

    // ----------------------------------------------------------- medical
    public static final DeferredItem<Item> RAG = medical("rag", 16, 1.5f, ItemUseAnimation.BRUSH, SoundEvents.ARMOR_EQUIP_LEATHER);
    public static final DeferredItem<Item> BANDAGE = medical("bandage", 8, 1.5f, ItemUseAnimation.BRUSH, SoundEvents.ARMOR_EQUIP_LEATHER);
    public static final DeferredItem<Item> DISINFECTANT_SPRAY = medical("disinfectant_spray", 4, 1.5f, ItemUseAnimation.BRUSH, SoundEvents.GENERIC_DRINK);
    public static final DeferredItem<Item> SPLINT = medical("splint", 4, 3f, ItemUseAnimation.BRUSH, SoundEvents.ARMOR_EQUIP_LEATHER);
    public static final DeferredItem<Item> MORPHINE = medical("morphine_autoinjector", 4, 1f, ItemUseAnimation.BOW, SoundEvents.ARMOR_EQUIP_LEATHER);
    public static final DeferredItem<Item> EPINEPHRINE = medical("epinephrine_autoinjector", 4, 1f, ItemUseAnimation.BOW, SoundEvents.ARMOR_EQUIP_LEATHER);
    public static final DeferredItem<Item> TETRACYCLINE = medical("tetracycline_pills", 8, 1f, ItemUseAnimation.EAT, SoundEvents.GENERIC_EAT);
    public static final DeferredItem<Item> CHARCOAL = medical("charcoal_tablets", 8, 1f, ItemUseAnimation.EAT, SoundEvents.GENERIC_EAT);
    public static final DeferredItem<Item> MULTIVITAMINS = medical("multivitamins", 8, 1f, ItemUseAnimation.EAT, SoundEvents.GENERIC_EAT);
    public static final DeferredItem<Item> BLOOD_TEST_KIT = medical("blood_test_kit", 4, 2f, ItemUseAnimation.NONE, SoundEvents.ARMOR_EQUIP_LEATHER);
    public static final DeferredItem<Item> BLOOD_BAG_EMPTY = medical("blood_bag_empty", 4, 4f, ItemUseAnimation.BOW, SoundEvents.ARMOR_EQUIP_LEATHER);
    public static final DeferredItem<Item> BLOOD_BAG = medical("blood_bag", 1, 4f, ItemUseAnimation.BOW, SoundEvents.ARMOR_EQUIP_LEATHER);
    public static final DeferredItem<Item> SALINE_BAG = medical("saline_bag", 4, 4f, ItemUseAnimation.BOW, SoundEvents.ARMOR_EQUIP_LEATHER);
    public static final DeferredItem<Item> IV_KIT = ITEMS.registerSimpleItem("iv_kit", p -> p.stacksTo(8));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("wasteline", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.wasteline"))
            .icon(() -> BANDAGE.get().getDefaultInstance())
            .displayItems((params, output) -> ITEMS.getEntries().forEach(e -> output.accept(e.get())))
            .build());

    private WastelineItems() {
    }

    /** A raid tool: wears down with each successful use, takes a while. */
    private static DeferredItem<Item> raidTool(String name, int uses, float seconds) {
        return ITEMS.registerSimpleItem(name, p -> p.stacksTo(1).durability(uses).component(DataComponents.CONSUMABLE,
                Consumable.builder().consumeSeconds(seconds).animation(ItemUseAnimation.BOW)
                        .sound(SoundEvents.ARMOR_EQUIP_CHAIN).hasConsumeParticles(false).build()));
    }

    /** Clothing worn in a vanilla armor slot. Gives no armor; warmth comes from the wasteline:clothing data map. */
    private static DeferredItem<Item> clothing(String name, EquipmentSlot slot) {
        return ITEMS.registerSimpleItem(name, p -> p.stacksTo(1).component(DataComponents.EQUIPPABLE,
                Equippable.builder(slot).setEquipSound(SoundEvents.ARMOR_EQUIP_LEATHER).build()));
    }

    /** A repair kit: hold use for a few seconds with the item to repair in the off hand. Wears out. */
    private static DeferredItem<Item> kit(String name, int uses) {
        return ITEMS.registerSimpleItem(name, p -> p.stacksTo(1).durability(uses).component(DataComponents.CONSUMABLE,
                Consumable.builder().consumeSeconds(3f).animation(ItemUseAnimation.NONE)
                        .sound(SoundEvents.ARMOR_EQUIP_LEATHER).hasConsumeParticles(false).build()));
    }

    private static DeferredItem<Item> medical(String name, int stack, float seconds, ItemUseAnimation anim,
                                              Holder<SoundEvent> sound) {
        UnaryOperator<Item.Properties> props = p -> p.stacksTo(stack).component(DataComponents.CONSUMABLE,
                Consumable.builder().consumeSeconds(seconds).animation(anim).sound(sound)
                        .hasConsumeParticles(false).build());
        return ITEMS.registerSimpleItem(name, props);
    }

    public static void register(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
        COMPONENTS.register(modEventBus);
        TABS.register(modEventBus);
    }
}
