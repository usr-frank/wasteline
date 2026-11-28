package com.wasteline.registry;

import java.util.function.UnaryOperator;

import com.wasteline.WastelineMod;
import com.wasteline.medical.BloodType;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.CreativeModeTab;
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

    // ----------------------------------------------------------- medical
    public static final DeferredItem<Item> RAG = medical("rag", 16, 3f, ItemUseAnimation.NONE, SoundEvents.ARMOR_EQUIP_LEATHER);
    public static final DeferredItem<Item> BANDAGE = medical("bandage", 8, 2f, ItemUseAnimation.NONE, SoundEvents.ARMOR_EQUIP_LEATHER);
    public static final DeferredItem<Item> DISINFECTANT_SPRAY = medical("disinfectant_spray", 4, 1.5f, ItemUseAnimation.NONE, SoundEvents.GENERIC_DRINK);
    public static final DeferredItem<Item> SPLINT = medical("splint", 4, 4f, ItemUseAnimation.NONE, SoundEvents.ARMOR_EQUIP_LEATHER);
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
