package com.wasteline.navigation;

import net.minecraft.util.Mth;

/** Pure navigation and radio rules: compass bearings and radio channels. */
public final class NavRules {
    private static final String[] POINTS = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};

    private NavRules() {
    }

    /** Compass bearing in whole degrees, 0 = north, 90 = east (Minecraft yaw 180 faces north). */
    public static int bearing(float yaw) {
        return Math.floorMod(Math.round(Mth.wrapDegrees(yaw) + 180f), 360);
    }

    /** The nearest of the eight compass points for a bearing. */
    public static String cardinal(int bearing) {
        return POINTS[Math.floorMod(Math.round(bearing / 45f), 8)];
    }

    /** Next radio channel when the dial is turned: off (0), 1 .. channels, then off again. */
    public static int nextChannel(int channel, int channels) {
        return channel >= channels || channel < 0 ? 0 : channel + 1;
    }

    /** Whether a receiver at this squared distance hears a transmission on its channel. */
    public static boolean hears(int senderChannel, int receiverChannel, double distanceSqr, double range) {
        return senderChannel > 0 && senderChannel == receiverChannel && distanceSqr <= range * range;
    }
}
