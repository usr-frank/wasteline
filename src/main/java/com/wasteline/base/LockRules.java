package com.wasteline.base;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/** Pure rules for code locks and the raid schedule. */
public final class LockRules {

    public enum Result { OPENED, WRONG, NOW_FROZEN, FROZEN }

    /** The mutable bits of a lock that an attempt changes. */
    public static final class Attempts {
        public int failed;
        public long frozenUntil;
    }

    private LockRules() {
    }

    public static boolean validCode(String code, int digits) {
        return code != null && code.length() == digits && code.chars().allMatch(Character::isDigit);
    }

    /**
     * Tries a code. Wrong codes count up; reaching {@code maxAttempts} freezes the lock for
     * {@code freezeTicks}; while frozen every attempt is refused, even the right code.
     */
    public static Result attempt(String code, String input, Attempts a, long now, int maxAttempts, long freezeTicks) {
        if (now < a.frozenUntil) {
            return Result.FROZEN;
        }
        if (code.equals(input)) {
            a.failed = 0;
            return Result.OPENED;
        }
        a.failed++;
        if (a.failed >= maxAttempts) {
            a.failed = 0;
            a.frozenUntil = now + freezeTicks;
            return Result.NOW_FROZEN;
        }
        return Result.WRONG;
    }

    /**
     * Whether raid tools work at {@code time}. Windows are "DAY HH-HH" (DAY = MON..SUN or ALL,
     * end hour exclusive, may wrap past midnight). No windows = always allowed.
     */
    public static boolean raidAllowed(List<? extends String> windows, LocalDateTime time) {
        if (windows.isEmpty()) {
            return true;
        }
        for (String w : windows) {
            String[] parts = w.trim().toUpperCase(Locale.ROOT).split("\\s+");
            if (parts.length != 2) {
                continue;
            }
            String[] hours = parts[1].split("-");
            try {
                int from = Integer.parseInt(hours[0]);
                int to = Integer.parseInt(hours[1]);
                boolean dayOk = parts[0].equals("ALL")
                        || time.getDayOfWeek() == DayOfWeek.valueOf(fullDay(parts[0]));
                int h = time.getHour();
                boolean hourOk = from <= to ? (h >= from && h < to) : (h >= from || h < to);
                if (dayOk && hourOk) {
                    return true;
                }
            } catch (RuntimeException ignored) {
                // a bad window never allows anything
            }
        }
        return false;
    }

    private static String fullDay(String d) {
        for (DayOfWeek day : DayOfWeek.values()) {
            if (day.name().startsWith(d)) {
                return day.name();
            }
        }
        return d;
    }
}
