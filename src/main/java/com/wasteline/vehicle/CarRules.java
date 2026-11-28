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
}
