package com.wasteline.infected;

import com.wasteline.config.WastelineConfig;

import net.minecraft.world.phys.Vec3;

/**
 * How infected perceive survivors, as pure rules: a sight cone shortened by
 * crouching and night, line of sight, and a memory that gives up on a target
 * nobody has seen for a while.
 */
public final class Senses {

    /** Sight settings (from config, or built directly by tests). */
    public record Sight(double range, double fovDegrees, double crouchMultiplier, double nightMultiplier) {
        public static Sight fromConfig() {
            return new Sight(WastelineConfig.SIGHT_RANGE.get(), WastelineConfig.FIELD_OF_VIEW.get(),
                    WastelineConfig.CROUCH_SIGHT_MULTIPLIER.get(), WastelineConfig.NIGHT_SIGHT_MULTIPLIER.get());
        }
    }

    private Senses() {
    }

    /** How far this observer can see this target right now. */
    public static double effectiveRange(Sight s, double typeMultiplier, boolean targetCrouching, boolean night) {
        double r = s.range() * typeMultiplier;
        if (targetCrouching) r *= s.crouchMultiplier();
        if (night) r *= s.nightMultiplier();
        return r;
    }

    /**
     * Whether the observer sees the target.
     *
     * @param needCone true when looking for a new target (must be in front); a chased target only needs line of sight
     */
    public static boolean sees(Sight s, double typeMultiplier, Vec3 eyes, Vec3 look, Vec3 target,
                               boolean targetCrouching, boolean night, boolean lineOfSight, boolean needCone) {
        if (!lineOfSight) {
            return false;
        }
        Vec3 to = target.subtract(eyes);
        double range = effectiveRange(s, typeMultiplier, targetCrouching, night);
        if (to.lengthSqr() > range * range) {
            return false;
        }
        if (!needCone || s.fovDegrees() >= 360.0) {
            return true;
        }
        Vec3 dir = to.normalize();
        double cos = dir.dot(look.normalize());
        return cos >= Math.cos(Math.toRadians(s.fovDegrees() / 2.0));
    }

    /** True once a chased target has gone unseen for longer than the configured time. */
    public static boolean lost(long now, long lastSeen, int loseTicks) {
        return now - lastSeen > loseTicks;
    }
}
