package com.wasteline.infected;

/** The six infected types. Stats per type: wasteline:infected_stats data map. */
public enum InfectedKind {
    CIVILIAN, POLICE, SOLDIER, ARMORED, SCREAMER, HAZMAT;

    public String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    public static InfectedKind byId(String id) {
        for (InfectedKind k : values()) {
            if (k.id().equals(id)) {
                return k;
            }
        }
        return null;
    }
}
