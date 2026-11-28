package com.wasteline.gametest;

import java.util.List;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import com.wasteline.config.WastelineConfig;
import com.wasteline.registry.WastelineEntities;
import com.wasteline.registry.WastelineItems;
import com.wasteline.vehicle.Car;
import com.wasteline.vehicle.CarRules;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

/** Phase 9 GameTests: what a car needs to run, how it accelerates and steers, fuel, saving. */
final class VehicleGameTests {
    private VehicleGameTests() {
    }

    static void registerAll() {
        WastelineGameTests.test("car_needs_battery_plug_wheels_and_fuel", VehicleGameTests::needsParts);
        WastelineGameTests.test("car_speed_rules", VehicleGameTests::speedRules);
        WastelineGameTests.test("car_steering_rules", VehicleGameTests::steeringRules);
        WastelineGameTests.test("car_parts_compartment_and_refuel", VehicleGameTests::compartmentAndRefuel);
        WastelineGameTests.test("car_burns_fuel_while_driven", VehicleGameTests::burnsFuel);
        WastelineGameTests.test("car_saves_parts_and_fuel", VehicleGameTests::savesPartsAndFuel);
        WastelineGameTests.test("car_stalls_in_deep_water", VehicleGameTests::stallsInWater);
        WastelineGameTests.test("removing_car_parts_needs_lug_wrench", VehicleGameTests::partsNeedWrench);
    }

    private static List<ItemStack> fullSet() {
        return List.of(new ItemStack(WastelineItems.CAR_BATTERY.get()), new ItemStack(WastelineItems.SPARK_PLUG.get()),
                new ItemStack(WastelineItems.RADIATOR.get()), new ItemStack(WastelineItems.CAR_WHEEL.get(), 4));
    }

    private static Car spawnCar(GameTestHelper h) {
        return h.spawn(WastelineEntities.CAR.get(), new BlockPos(1, 1, 1));
    }

    private static void fill(Car car, List<ItemStack> items) {
        for (int i = 0; i < items.size(); i++) {
            car.parts().setItem(i, items.get(i).copy());
        }
    }

    private static void needsParts(GameTestHelper h) {
        CarRules.Parts all = CarRules.Parts.of(fullSet());
        h.assertTrue(all.canDrive() && all.radiator(), "a full set of parts drives");
        h.assertFalse(CarRules.ready(all, 0f), "no fuel, no driving");
        h.assertTrue(CarRules.ready(all, 1f), "parts and fuel: ready");
        h.assertFalse(CarRules.Parts.of(fullSet().subList(1, 4)).canDrive(), "no battery, no start");
        h.assertFalse(CarRules.Parts.of(List.of(fullSet().get(0), fullSet().get(2), fullSet().get(3))).canDrive(),
                "no spark plug, no start");
        h.assertFalse(CarRules.Parts.of(List.of(fullSet().get(0), fullSet().get(1),
                new ItemStack(WastelineItems.CAR_WHEEL.get(), 3))).canDrive(), "three wheels are not enough");
        h.assertTrue(CarRules.Parts.of(List.of(fullSet().get(0), fullSet().get(1), fullSet().get(3))).canDrive(),
                "a car runs without a radiator (but overheats)");
        h.succeed();
    }

    private static void speedRules(GameTestHelper h) {
        CarRules.Tuning t = CarRules.Tuning.fromConfig();
        float s = 0f;
        for (int i = 0; i < 2000; i++) {
            s = CarRules.speed(s, true, false, true, true, t);
        }
        h.assertTrue(Math.abs(s - t.maxSpeed()) < 1e-4, "full throttle reaches top speed");
        float hot = 0f;
        for (int i = 0; i < 2000; i++) {
            hot = CarRules.speed(hot, true, false, true, false, t);
        }
        h.assertTrue(Math.abs(hot - t.maxSpeed() * t.noRadiatorSpeed()) < 1e-4, "without a radiator top speed is cut");
        h.assertTrue(CarRules.speed(0f, true, false, false, true, t) == 0f, "a dead car does not accelerate");
        float braking = CarRules.speed(s, false, true, true, true, t);
        h.assertTrue(braking < s && braking >= 0f, "brake slows the car without reversing at once");
        float reverse = 0f;
        for (int i = 0; i < 2000; i++) {
            reverse = CarRules.speed(reverse, false, true, true, true, t);
        }
        h.assertTrue(Math.abs(reverse + t.reverseSpeed()) < 1e-4, "reverse tops out at reverse speed");
        float coast = s;
        for (int i = 0; i < 400; i++) {
            coast = CarRules.speed(coast, false, false, true, true, t);
        }
        h.assertTrue(coast == 0f, "a coasting car rolls to a stop");
        h.succeed();
    }

    private static void steeringRules(GameTestHelper h) {
        CarRules.Tuning t = CarRules.Tuning.fromConfig();
        h.assertTrue(CarRules.turn(0f, true, false, t) == 0f, "a parked car does not turn");
        float fwd = CarRules.turn(t.maxSpeed(), true, false, t);
        float back = CarRules.turn(-t.maxSpeed(), true, false, t);
        h.assertTrue(fwd < 0f && back > 0f, "steering reverses when backing up");
        h.assertTrue(Math.abs(fwd + t.turnRate()) < 1e-4, "full steering at speed turns at the turn rate");
        h.assertTrue(CarRules.turn(t.maxSpeed(), true, true, t) == 0f, "left and right cancel");
        h.succeed();
    }

    private static void compartmentAndRefuel(GameTestHelper h) {
        Car car = spawnCar(h);
        h.assertFalse(car.ready(), "an empty car is not ready");
        fill(car, fullSet());
        h.assertFalse(car.ready(), "parts without fuel: not ready");
        FakePlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "test-driver"));
        try {
            ItemStack can = new ItemStack(WastelineItems.JERRYCAN.get());
            can.set(WastelineItems.FUEL.get(), 10f);
            p.setItemInHand(InteractionHand.MAIN_HAND, can);
            car.interact(p, InteractionHand.MAIN_HAND, Vec3.ZERO);
            h.assertTrue(Math.abs(car.fuel() - 10f) < 1e-3, "pouring a 10 L can fills 10 L");
            h.assertTrue(can.getOrDefault(WastelineItems.FUEL.get(), -1f) == 0f, "the can is empty");
            h.assertTrue(car.ready(), "parts and fuel: ready");
            car.parts().setItem(0, ItemStack.EMPTY); // pull the battery
            h.assertFalse(car.ready(), "removing the battery stops the car");
            car.setFuel(1_000f);
            h.assertTrue(car.fuel() == WastelineConfig.CAR_TANK.get().floatValue(), "the tank cannot overfill");
            h.succeed();
        } finally {
            p.discard();
            car.discard();
        }
    }

    private static void burnsFuel(GameTestHelper h) {
        Car car = spawnCar(h);
        fill(car, fullSet());
        car.setFuel(5f);
        // NeoForge's FakePlayer refuses to ride, so an armor stand sits at the wheel.
        var p = h.spawn(net.minecraft.world.entity.EntityType.ARMOR_STAND, new BlockPos(1, 1, 1));
        try {
            Vec3 start = car.position();
            double perBlock = WastelineConfig.CAR_FUEL_PER_BLOCK.get();
            car.burnFuel(); // reference point
            car.setPos(start.x, start.y, start.z + 3);
            car.burnFuel();
            h.assertTrue(car.fuel() == 5f, "an empty car pushed along burns nothing");
            h.assertTrue(p.startRiding(car, true, false), "the driver gets in");
            for (int i = 1; i <= 20; i++) {
                car.setPos(start.x, start.y, start.z + 3 + i * 0.25); // 0.25 blocks per tick, 5 blocks in all
                car.burnFuel();
            }
            float used = 5f - car.fuel();
            double expected = 5 * perBlock;
            h.assertTrue(Math.abs(used - expected) < 1e-4,
                    "fuel used (" + used + ") matches distance driven (expected " + expected + ")");
            car.setPos(start.x, start.y, start.z + 100); // teleports are not driving
            car.burnFuel();
            h.assertTrue(Math.abs(5f - car.fuel() - used) < 1e-6, "a teleport burns nothing");
            h.succeed();
        } finally {
            p.stopRiding();
            p.discard();
            car.discard();
        }
    }

    private static void partsNeedWrench(GameTestHelper h) {
        FakePlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "test-mechanic"));
        try {
            Car car = spawnCar(h);
            car.parts().setItem(0, new ItemStack(WastelineItems.CAR_BATTERY.get()));
            var menu = car.partsMenu(0, p.getInventory(), p);
            menu.clicked(0, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, p);
            h.assertTrue(menu.getCarried().isEmpty() && car.parts().getItem(0).is(WastelineItems.CAR_BATTERY.get()),
                    "bare hands cannot unbolt a fitted part");
            menu.clicked(1, 0, net.minecraft.world.inventory.ContainerInput.QUICK_MOVE, p);
            h.assertTrue(car.parts().getItem(0).is(WastelineItems.CAR_BATTERY.get()), "shift-click cannot unbolt it either");
            p.getInventory().add(new ItemStack(WastelineItems.LUG_WRENCH.get()));
            menu.clicked(0, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, p);
            h.assertTrue(menu.getCarried().is(WastelineItems.CAR_BATTERY.get()) && car.parts().getItem(0).isEmpty(),
                    "with a lug wrench the part comes out");
            menu.clicked(0, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, p);
            h.assertTrue(car.parts().getItem(0).is(WastelineItems.CAR_BATTERY.get()), "parts can always be fitted");
            car.discard();
            h.succeed();
        } finally {
            p.discard();
        }
    }

    private static void stallsInWater(GameTestHelper h) {
        Car car = spawnCar(h);
        h.runAfterDelay(2, () -> {
            h.assertFalse(car.isFlooded(), "a car on dry ground is not flooded");
            for (int x = 0; x < 3; x++) {
                for (int z = 0; z < 3; z++) {
                    for (int y = 1; y < 3; y++) {
                        h.setBlock(new BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.WATER);
                    }
                }
            }
        });
        h.runAfterDelay(6, () -> {
            try {
                h.assertTrue(car.isFlooded(), "a car in deep water is flooded");
                h.succeed();
            } finally {
                car.discard();
            }
        });
    }

    private static void savesPartsAndFuel(GameTestHelper h) {
        Car car = spawnCar(h);
        fill(car, fullSet());
        car.setFuel(12.5f);
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, h.getLevel().registryAccess());
        car.saveWithoutId(out);
        Car copy = spawnCar(h);
        try {
            copy.load(TagValueInput.create(ProblemReporter.DISCARDING, h.getLevel().registryAccess(), out.buildResult()));
            h.assertTrue(Math.abs(copy.fuel() - 12.5f) < 1e-3, "fuel is saved");
            h.assertTrue(copy.parts().countItem(WastelineItems.CAR_WHEEL.get()) == 4, "wheels are saved");
            h.assertTrue(copy.ready(), "a loaded car with parts and fuel is ready");
            h.succeed();
        } finally {
            car.discard();
            copy.discard();
        }
    }
}
