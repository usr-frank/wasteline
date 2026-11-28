package com.wasteline.gametest;

import java.util.function.Consumer;

import com.wasteline.WastelineMod;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registers WASTELINE's GameTest functions. Each function is bound to a test
 * instance JSON in {@code data/wasteline/test_instance/}.
 */
public final class WastelineGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> TEST_FUNCTIONS =
            DeferredRegister.create(BuiltInRegistries.TEST_FUNCTION, WastelineMod.MOD_ID);

    /** Phase 0 smoke test: proves the mod loads and the GameTest pipeline runs. */
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SMOKE =
            TEST_FUNCTIONS.register("smoke", () -> WastelineGameTests::smoke);

    private WastelineGameTests() {
    }

    public static void register(IEventBus modEventBus) {
        TEST_FUNCTIONS.register(modEventBus);
    }

    private static void smoke(GameTestHelper helper) {
        helper.succeed();
    }
}
