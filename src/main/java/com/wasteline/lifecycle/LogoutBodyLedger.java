package com.wasteline.lifecycle;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.wasteline.WastelineMod;

import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Server-wide record of logout bodies: which body belongs to which absent
 * survivor, and which survivors were killed while away (they die on next login).
 */
public final class LogoutBodyLedger extends SavedData {
    private final Map<UUID, UUID> bodyByOwner;
    private final Set<UUID> killedWhileAway;

    public LogoutBodyLedger() {
        this(new HashMap<>(), new HashSet<>());
    }

    private LogoutBodyLedger(Map<UUID, UUID> bodyByOwner, Set<UUID> killedWhileAway) {
        this.bodyByOwner = new HashMap<>(bodyByOwner);
        this.killedWhileAway = new HashSet<>(killedWhileAway);
    }

    private static final Codec<LogoutBodyLedger> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, UUIDUtil.CODEC).optionalFieldOf("bodies", Map.of())
                    .forGetter(l -> l.bodyByOwner),
            UUIDUtil.CODEC.listOf().optionalFieldOf("killed_while_away", List.of())
                    .forGetter(l -> new ArrayList<>(l.killedWhileAway))
    ).apply(i, (bodies, killed) -> new LogoutBodyLedger(bodies, new HashSet<>(killed))));

    public static final SavedDataType<LogoutBodyLedger> TYPE =
            new SavedDataType<>(WastelineMod.id("logout_bodies"), LogoutBodyLedger::new, CODEC);

    public static LogoutBodyLedger get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    public void putBody(UUID owner, UUID body) {
        bodyByOwner.put(owner, body);
        setDirty();
    }

    /** Removes and returns the owner's body id, if one is recorded. */
    public UUID takeBody(UUID owner) {
        UUID body = bodyByOwner.remove(owner);
        if (body != null) {
            setDirty();
        }
        return body;
    }

    /** Forgets the body only if it is still the one recorded for this owner. */
    public void forgetBody(UUID owner, UUID body) {
        if (body.equals(bodyByOwner.get(owner))) {
            bodyByOwner.remove(owner);
            setDirty();
        }
    }

    public void markKilled(UUID owner) {
        killedWhileAway.add(owner);
        setDirty();
    }

    /** Returns true (and clears the flag) if the owner was killed while away. */
    public boolean takeKilled(UUID owner) {
        boolean killed = killedWhileAway.remove(owner);
        if (killed) {
            setDirty();
        }
        return killed;
    }
}
