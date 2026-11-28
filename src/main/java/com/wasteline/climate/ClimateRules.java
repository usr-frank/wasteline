package com.wasteline.climate;

/**
 * Body heat and wetness as pure rules. The event layer measures the surroundings
 * into an {@link Environment}; GameTests build one directly.
 */
public final class ClimateRules {

    /**
     * What the surroundings are like for one survivor right now.
     *
     * @param biomeTemp    vanilla biome temperature (plains 0.8, desert 2.0, snowy 0.0)
     * @param aboveSeaLevel blocks above sea level (negative below)
     * @param rainOnPlayer rain or snow is falling on the survivor
     * @param sheltered    there is a roof overhead
     * @param fireNearness 0 (no fire in range) to 1 (right next to one)
     * @param inWater      swimming or standing in water
     */
    public record Environment(float biomeTemp, float aboveSeaLevel, boolean night, boolean rainOnPlayer,
                              boolean sheltered, float fireNearness, boolean inWater) {
    }

    public enum Feeling { FREEZING, COLD, COMFORTABLE, WARM, HOT }

    private ClimateRules() {
    }

    /** Air temperature in degrees Celsius. */
    public static float airTemp(Environment e, ClimateParams p) {
        float t = e.biomeTemp() * p.tempPerBiomeUnit() + p.tempOffset();
        t -= Math.max(0f, e.aboveSeaLevel()) * p.altitudeDropPerBlock();
        if (e.night()) t -= p.nightDrop();
        if (e.rainOnPlayer()) t -= p.rainDrop();
        if (e.sheltered()) t += p.shelterBonus();
        if (e.inWater()) t -= p.waterDrop();
        t += e.fireNearness() * p.fireHeat();
        return t;
    }

    /** What the survivor feels: air plus clothing warmth minus the chill of wet skin. */
    public static float feltTemp(float airTemp, float insulation, float skinWetness, ClimateParams p) {
        return airTemp + insulation * p.insulationDegrees() - skinWetness * p.wetSkinPenalty();
    }

    /** The body heat the survivor is drifting toward, -1 to 1. */
    public static float targetHeat(float feltTemp, ClimateParams p) {
        return Math.clamp((feltTemp - p.comfortTemp()) / p.comfortRange(), -1f, 1f);
    }

    /**
     * One second: body heat drifts toward the target; skin gets wet in rain or water
     * (rain only as far as clothing lets it through) and dries otherwise, faster by a fire.
     */
    public static void tickSecond(ClimateState s, Environment e, float insulation, float rainThrough, ClimateParams p) {
        float felt = feltTemp(airTemp(e, p), insulation, s.skinWetness(), p);
        float target = targetHeat(felt, p);
        float before = s.heat();
        float step = Math.min(p.heatChangeRate(), Math.abs(target - before));
        s.setHeat(before + Math.signum(target - before) * step);
        s.setFeltTemp(felt);
        s.setHeatRate(s.heat() - before);

        if (e.inWater()) {
            s.setSkinWetness(s.skinWetness() + p.swimWetRate());
        } else if (e.rainOnPlayer() && rainThrough > 0f) {
            s.setSkinWetness(s.skinWetness() + p.rainWetRate() * rainThrough);
        } else {
            s.setSkinWetness(s.skinWetness() - dryRate(e, p));
        }
    }

    /** New wetness of a clothing piece after one second. */
    public static float clothingWetness(float wetness, float waterproof, Environment e, ClimateParams p) {
        if (e.inWater()) {
            return Math.min(1f, wetness + p.swimWetRate());
        }
        if (e.rainOnPlayer()) {
            return Math.min(1f, wetness + p.rainWetRate() * (1f - waterproof));
        }
        return Math.max(0f, wetness - dryRate(e, p));
    }

    private static float dryRate(Environment e, ClimateParams p) {
        return p.dryRate() + e.fireNearness() * p.fireDryRate();
    }

    public static Feeling feeling(float heat, ClimateParams p) {
        if (heat <= p.freezingThreshold()) return Feeling.FREEZING;
        if (heat <= p.coldThreshold()) return Feeling.COLD;
        if (heat >= (1f + p.hotThreshold()) / 2f) return Feeling.HOT;
        if (heat >= p.hotThreshold()) return Feeling.WARM;
        return Feeling.COMFORTABLE;
    }

    /** Per-minute chance of catching a cold right now. */
    public static double coldChancePerMinute(ClimateState s, ClimateParams p) {
        return switch (feeling(s.heat(), p)) {
            case FREEZING -> Math.min(1.0, 2.0 * p.coldCatchChancePerMinute());
            case COLD -> p.coldCatchChancePerMinute();
            default -> 0.0;
        };
    }
}
