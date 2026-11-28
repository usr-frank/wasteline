package com.wasteline.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import com.wasteline.WastelineMod;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registers WASTELINE's GameTests in code: each test is a function plus a
 * test instance using the shared empty structure and environment. Run them
 * with {@code ./gradlew runGameTestServer} or {@code /test runall} in a dev world.
 */
public final class WastelineGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> TEST_FUNCTIONS =
            DeferredRegister.create(BuiltInRegistries.TEST_FUNCTION, WastelineMod.MOD_ID);
    private static final List<String> NAMES = new ArrayList<>();
    private static final Identifier STRUCTURE = WastelineMod.id("empty_3x3x3");
    private static final int MAX_TICKS = 100;

    static {
        test("smoke", GameTestHelper::succeed);
        BodyGameTests.registerAll();
        MedicalGameTests.registerAll();
        ClimateGameTests.registerAll();
        ScarcityGameTests.registerAll();
        InfectedGameTests.registerAll();
        GunfireGameTests.registerAll();
        BaseGameTests.registerAll();
        HazardGameTests.registerAll();
        VehicleGameTests.registerAll();
        NavigationGameTests.registerAll();
        WorldGameTests.registerAll();
        PlaytestFixGameTests.registerAll();
    }

    private WastelineGameTests() {
    }

    /** Declares one test; call from static initialisers of test classes. */
    static void test(String name, Consumer<GameTestHelper> function) {
        TEST_FUNCTIONS.register(name, () -> function);
        NAMES.add(name);
    }

    public static void register(IEventBus modEventBus) {
        TEST_FUNCTIONS.register(modEventBus);
        modEventBus.addListener(WastelineGameTests::registerTests);
    }

    private static void registerTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(WastelineMod.id("default"));
        for (String name : NAMES) {
            ResourceKey<Consumer<GameTestHelper>> function =
                    ResourceKey.create(Registries.TEST_FUNCTION, WastelineMod.id(name));
            event.registerTest(WastelineMod.id(name), new FunctionGameTestInstance(function,
                    new TestData<>(environment, STRUCTURE, MAX_TICKS, 0, true)));
        }
    }
}
