package com.wasteline.registry;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;

import com.wasteline.WastelineMod;
import com.wasteline.infected.BrownBear;
import com.wasteline.infected.Infected;
import com.wasteline.infected.InfectedKind;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Entity types: the six infected (wasteline:infected_civilian ...) and the brown bear. */
public final class WastelineEntities {
    private static final DeferredRegister<EntityType<?>> TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, WastelineMod.MOD_ID);

    public static final Map<InfectedKind, Supplier<EntityType<Infected>>> INFECTED = new EnumMap<>(InfectedKind.class);

    static {
        for (InfectedKind kind : InfectedKind.values()) {
            String name = "infected_" + kind.id();
            INFECTED.put(kind, TYPES.register(name, () -> EntityType.Builder
                    .<Infected>of((type, level) -> new Infected(type, level, kind), MobCategory.MONSTER)
                    .sized(0.6f, 1.95f)
                    .eyeHeight(1.74f)
                    .clientTrackingRange(8)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, WastelineMod.id(name)))));
        }
    }

    public static final Supplier<EntityType<BrownBear>> BROWN_BEAR = TYPES.register("brown_bear", () -> EntityType.Builder
            .<BrownBear>of(BrownBear::new, MobCategory.CREATURE)
            .sized(1.4f, 1.4f)
            .clientTrackingRange(10)
            .build(ResourceKey.create(Registries.ENTITY_TYPE, WastelineMod.id("brown_bear"))));

    public static final Supplier<EntityType<com.wasteline.vehicle.Car>> CAR = TYPES.register("car", () -> EntityType.Builder
            .<com.wasteline.vehicle.Car>of(com.wasteline.vehicle.Car::new, MobCategory.MISC)
            .sized(2.0f, 1.5f)
            .clientTrackingRange(10)
            .build(ResourceKey.create(Registries.ENTITY_TYPE, WastelineMod.id("car"))));

    private WastelineEntities() {
    }

    public static EntityType<Infected> infected(InfectedKind kind) {
        return INFECTED.get(kind).get();
    }

    public static void register(IEventBus modEventBus) {
        TYPES.register(modEventBus);
        modEventBus.addListener(WastelineEntities::attributes);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        for (Supplier<EntityType<Infected>> t : INFECTED.values()) {
            event.put(t.get(), Zombie.createAttributes().build());
        }
        event.put(BROWN_BEAR.get(), BrownBear.createAttributes().build());
    }
}
