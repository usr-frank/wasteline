package com.wasteline.medical;

import java.util.List;

import com.mojang.serialization.Codec;

import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;

/** ABO/Rh blood types. A transfusion is safe only from a compatible donor. */
public enum BloodType implements StringRepresentable {
    O_NEG("O-", false, false, false), O_POS("O+", false, false, true),
    A_NEG("A-", true, false, false), A_POS("A+", true, false, true),
    B_NEG("B-", false, true, false), B_POS("B+", false, true, true),
    AB_NEG("AB-", true, true, false), AB_POS("AB+", true, true, true);

    public static final Codec<BloodType> CODEC = StringRepresentable.fromEnum(BloodType::values);

    private final String label;
    private final boolean a;
    private final boolean b;
    private final boolean rh;

    BloodType(String label, boolean a, boolean b, boolean rh) {
        this.label = label;
        this.a = a;
        this.b = b;
        this.rh = rh;
    }

    public String label() {
        return label;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    /** True if this recipient can safely receive blood from {@code donor}. */
    public boolean canReceiveFrom(BloodType donor) {
        return (a || !donor.a) && (b || !donor.b) && (rh || !donor.rh);
    }

    public static BloodType fromLabel(String label) {
        for (BloodType t : values()) {
            if (t.label.equalsIgnoreCase(label.trim())) {
                return t;
            }
        }
        return null;
    }

    /** Picks a type from {@code "TYPE:weight"} entries; falls back to O+ if the list is empty or invalid. */
    public static BloodType random(RandomSource random, List<? extends String> weights) {
        int total = 0;
        for (String w : weights) {
            total += weightOf(w);
        }
        if (total <= 0) {
            return O_POS;
        }
        int roll = random.nextInt(total);
        for (String w : weights) {
            roll -= weightOf(w);
            if (roll < 0) {
                BloodType t = fromLabel(w.substring(0, w.indexOf(':')));
                return t != null ? t : O_POS;
            }
        }
        return O_POS;
    }

    private static int weightOf(String entry) {
        try {
            return Math.max(0, Integer.parseInt(entry.substring(entry.indexOf(':') + 1).trim()));
        } catch (RuntimeException e) {
            return 0;
        }
    }
}
