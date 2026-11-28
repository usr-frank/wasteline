package com.wasteline.food;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.util.StringRepresentable;

/**
 * Freshness stamp on a perishable stack: what state it is in and the game time it
 * was made (rounded to the minute so fresh stacks still merge). Rotting is decided
 * from the age against the shelf life in the {@code wasteline:perishable} data map.
 */
public record FoodState(Kind kind, long madeAt) {

    public enum Kind implements StringRepresentable {
        RAW, COOKED, DRIED, BURNED, ROTTEN;
        public static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);
        @Override public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    /** Stamps are rounded to this many ticks so stacks made close together still stack. */
    public static final long BUCKET_TICKS = 1200;

    public static final Codec<FoodState> CODEC = RecordCodecBuilder.create(i -> i.group(
            Kind.CODEC.fieldOf("kind").forGetter(FoodState::kind),
            Codec.LONG.fieldOf("made_at").forGetter(FoodState::madeAt)
    ).apply(i, FoodState::new));

    public static FoodState made(Kind kind, long gameTime) {
        return new FoodState(kind, gameTime - Math.floorMod(gameTime, BUCKET_TICKS));
    }

    public FoodState withKind(Kind k) {
        return new FoodState(k, madeAt);
    }
}
