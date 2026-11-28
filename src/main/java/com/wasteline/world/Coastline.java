package com.wasteline.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * Density function {@code wasteline:coastline}: where a block lies relative to a coast that runs east-west
 * at {@code coast_z}, wobbling north and south with distance along it. Returns -1 deep inland (north),
 * 0 on the coast and +1 out at sea (south), over a band of {@code width} blocks. The coast world preset
 * mixes it into continentalness so the map has one long coastline with the sea to the south.
 */
public record Coastline(int coastZ, double width, double wobble, double wavelength) implements DensityFunction.SimpleFunction {
    public static final MapCodec<Coastline> DATA_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.fieldOf("coast_z").forGetter(Coastline::coastZ),
            Codec.doubleRange(1.0, 100_000.0).fieldOf("width").forGetter(Coastline::width),
            Codec.doubleRange(0.0, 100_000.0).fieldOf("wobble").forGetter(Coastline::wobble),
            Codec.doubleRange(1.0, 1_000_000.0).fieldOf("wavelength").forGetter(Coastline::wavelength)
    ).apply(i, Coastline::new));
    public static final KeyDispatchDataCodec<Coastline> CODEC = KeyDispatchDataCodec.of(DATA_CODEC);

    /** The coast's z at a given x: two sine waves so bays and headlands don't repeat too obviously. */
    public static double coastZAt(int coastZ, double wobble, double wavelength, double x) {
        double a = x / wavelength * Mth.TWO_PI;
        return coastZ + wobble * (0.65 * Math.sin(a) + 0.35 * Math.sin(a * 2.71 + 1.3));
    }

    /** -1 inland, 0 on the coast, +1 at sea. */
    public static double value(int coastZ, double width, double wobble, double wavelength, double x, double z) {
        return Mth.clamp((z - coastZAt(coastZ, wobble, wavelength, x)) / width, -1.0, 1.0);
    }

    @Override
    public double compute(FunctionContext context) {
        return value(coastZ, width, wobble, wavelength, context.blockX(), context.blockZ());
    }

    @Override
    public double minValue() {
        return -1.0;
    }

    @Override
    public double maxValue() {
        return 1.0;
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        return CODEC;
    }
}
