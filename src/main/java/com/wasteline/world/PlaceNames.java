package com.wasteline.world;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.jetbrains.annotations.Nullable;

import com.wasteline.WastelineMod;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Shows a settlement's name (from its sign) when a survivor walks into it. */
@EventBusSubscriber(modid = WastelineMod.MOD_ID)
public final class PlaceNames {
    private static final Map<UUID, String> CURRENT = new ConcurrentHashMap<>();

    private PlaceNames() {
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 40 != 0) {
            return;
        }
        String name = nameAt(player.level(), player);
        String before = CURRENT.getOrDefault(player.getUUID(), "");
        if (name == null) {
            name = "";
        }
        if (!name.equals(before)) {
            CURRENT.put(player.getUUID(), name);
            if (!name.isEmpty()) {
                player.sendSystemMessage(Component.literal(name).withStyle(ChatFormatting.GOLD), true);
            }
        }
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        CURRENT.remove(event.getEntity().getUUID());
    }

    /** The name of the settlement the player stands in (every piece carries it; signs show it too), or null. */
    public static @Nullable String nameAt(ServerLevel level, ServerPlayer player) {
        for (Structure structure : level.structureManager().getAllStructuresAt(player.blockPosition()).keySet()) {
            if (!(structure instanceof Settlement)) {
                continue;
            }
            StructureStart start = level.structureManager().getStructureAt(player.blockPosition(), structure);
            if (!start.isValid()) {
                continue;
            }
            for (StructurePiece piece : start.getPieces()) {
                if (piece instanceof SettlementPiece p && !p.label().isEmpty()) {
                    return p.label().split("\\|")[0];
                }
            }
        }
        return null;
    }
}
