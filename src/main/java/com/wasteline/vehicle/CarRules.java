package com.wasteline.vehicle;

import java.util.List;

import com.wasteline.config.WastelineConfig;
import com.wasteline.registry.WastelineItems;

import net.minecraft.world.item.ItemStack;

/** Pure car rules: what it needs to run, and how speed changes each tick. */
public final class CarRules {

    public record Tuning(float maxSpeed, float acceleration, float braking, float reverseSpeed, float turnRate,
                         float noRadiatorSpeed) {
        public static Tuning fromConfig() {
            return new Tuning(WastelineConfig.CAR_MAX_SPEED.get().floatValue(), WastelineConfig.CAR_ACCELERATION.get().floatValue(),
                    WastelineConfig.CAR_BRAKING.get().floatValue(), WastelineConfig.CAR_REVERSE_SPEED.get().floatValue(),
                    WastelineConfig.CAR_TURN_RATE.get().floatValue(), WastelineConfig.NO_RADIATOR_SPEED.get().floatValue());
        }
    }

    /** What the parts compartment holds. */
    public record Parts(boolean battery, boolean sparkPlug, boolean radiator, int wheels) {
        public static Parts of(List<ItemStack> items) {
            boolean battery = false, plug = false, radiator = false;
            int wheels = 0;
            for (ItemStack s : items) {
                if (s.is(WastelineItems.CAR_BATTERY.get())) battery = true;
                else if (s.is(WastelineItems.SPARK_PLUG.get())) plug = true;
                else if (s.is(WastelineItems.RADIATOR.get())) radiator = true;
                else if (s.is(WastelineItems.CAR_WHEEL.get())) wheels += s.getCount();
            }
            return new Parts(battery, plug, radiator, wheels);
        }

        /** The engine starts with a battery and a spark plug; the car rolls on four wheels. */
        public boolean canDrive() {
            return battery && sparkPlug && wheels >= 4;
        }
    }

    private CarRules() {
    }

    /** Whether an item is a car part (battery, spark plug, radiator, wheel). */
    public static boolean isPart(ItemStack s) {
        return s.is(WastelineItems.CAR_BATTERY.get()) || s.is(WastelineItems.SPARK_PLUG.get())
                || s.is(WastelineItems.RADIATOR.get()) || s.is(WastelineItems.CAR_WHEEL.get());
    }

    /** How many more of this part the car can take (0 if it is full or this isn't a part). */
    public static int room(Parts p, ItemStack part) {
        if (part.is(WastelineItems.CAR_BATTERY.get())) return p.battery() ? 0 : 1;
        if (part.is(WastelineItems.SPARK_PLUG.get())) return p.sparkPlug() ? 0 : 1;
        if (part.is(WastelineItems.RADIATOR.get())) return p.radiator() ? 0 : 1;
        if (part.is(WastelineItems.CAR_WHEEL.get())) return Math.max(0, 4 - p.wheels());
        return 0;
    }

    /** Translation keys of what the car still lacks, most important first ("fuel" included). */
    public static List<String> missing(Parts p, float fuel) {
        List<String> out = new java.util.ArrayList<>();
        if (!p.battery()) out.add("item.wasteline.car_battery");
        if (!p.sparkPlug()) out.add("item.wasteline.spark_plug");
        if (p.wheels() < 4) out.add("item.wasteline.car_wheel");
        if (!p.radiator()) out.add("item.wasteline.radiator");
        if (fuel <= 0f) out.add("hud.wasteline.fuel");
        return out;
    }

    public static boolean ready(Parts parts, float fuel) {
        return parts.canDrive() && fuel > 0f;
    }

    /** New speed after one tick of throttle/brake input. Positive is forward. */
    public static float speed(float speed, boolean forward, boolean back, boolean ready, boolean radiator, Tuning t) {
        float top = t.maxSpeed() * (radiator ? 1f : t.noRadiatorSpeed());
        if (forward && ready) {
            speed = Math.min(top, speed + t.acceleration());
        } else if (back && ready) {
            speed = speed > 0 ? Math.max(0f, speed - t.braking()) : Math.max(-t.reverseSpeed(), speed - t.acceleration());
        } else if (back) {
            speed = speed > 0 ? Math.max(0f, speed - t.braking()) : speed;
        } else {
            speed *= 0.97f; // rolling resistance
            if (Math.abs(speed) < 0.002f) speed = 0f;
        }
        return speed;
    }

    /** Degrees to turn this tick: steering only works while moving, and reverses when backing up. */
    public static float turn(float speed, boolean left, boolean right, Tuning t) {
        if (left == right || Math.abs(speed) < 0.01f) {
            return 0f;
        }
        float amount = t.turnRate() * Math.min(1f, Math.abs(speed) / 0.15f) * Math.signum(speed);
        return left ? -amount : amount;
    }

    public static float fuelUsed(double blocksMoved, double perBlock) {
        return (float) (blocksMoved * perBlock);
    }

    /** How a car is found in the world: its parts and litres of fuel. */
    public record Found(List<ItemStack> parts, float fuel) {
    }

    /**
     * A car found in a town or on a road. A drivable one has every part and a few litres; a wreck is missing
     * one to three things (battery, spark plug, radiator, or some wheels) and has at most a litre or two.
     */
    public static Found found(boolean drivable, net.minecraft.util.RandomSource random) {
        boolean battery = true, plug = true, radiator = true;
        int wheels = 4;
        float fuel;
        if (drivable) {
            fuel = 3f + random.nextFloat() * 5f;
        } else {
            fuel = random.nextFloat() * 2f;
            int missing = 1 + random.nextInt(3);
            for (int i = 0; i < missing; i++) {
                switch (random.nextInt(4)) {
                    case 0 -> battery = false;
                    case 1 -> plug = false;
                    case 2 -> radiator = false;
                    default -> wheels = Math.max(0, wheels - 1 - random.nextInt(2));
                }
            }
            if (battery && plug && wheels >= 4) {
                battery = false; // a wreck never starts as it is
            }
        }
        List<ItemStack> parts = new java.util.ArrayList<>();
        if (battery) parts.add(new ItemStack(WastelineItems.CAR_BATTERY.get()));
        if (plug) parts.add(new ItemStack(WastelineItems.SPARK_PLUG.get()));
        if (radiator) parts.add(new ItemStack(WastelineItems.RADIATOR.get()));
        if (wheels > 0) parts.add(new ItemStack(WastelineItems.CAR_WHEEL.get(), wheels));
        return new Found(parts, fuel);
    }
}
