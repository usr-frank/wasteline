package com.wasteline.registry;

import java.util.function.Supplier;

import com.mojang.serialization.MapCodec;
import com.wasteline.WastelineMod;
import com.wasteline.world.Coastline;
import com.wasteline.world.Settlement;
import com.wasteline.world.SettlementPiece;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** World generation: the coastline density function, and the town and military zone structures. */
public final class WastelineWorldgen {
    private static final DeferredRegister<MapCodec<? extends DensityFunction>> DENSITY_TYPES =
            DeferredRegister.create(Registries.DENSITY_FUNCTION_TYPE, WastelineMod.MOD_ID);
    private static final DeferredRegister<StructureType<?>> STRUCTURE_TYPES =
            DeferredRegister.create(Registries.STRUCTURE_TYPE, WastelineMod.MOD_ID);
    private static final DeferredRegister<StructurePieceType> PIECE_TYPES =
            DeferredRegister.create(Registries.STRUCTURE_PIECE, WastelineMod.MOD_ID);

    static {
        DENSITY_TYPES.register("coastline", () -> Coastline.DATA_CODEC);
    }

    public static final Supplier<StructureType<Settlement>> SETTLEMENT =
            STRUCTURE_TYPES.register("settlement", () -> () -> Settlement.CODEC);
    public static final Supplier<StructureType<com.wasteline.world.RoadNetwork>> ROAD_NETWORK =
            STRUCTURE_TYPES.register("road_network", () -> () -> com.wasteline.world.RoadNetwork.CODEC);
    public static final Supplier<StructurePieceType> SETTLEMENT_PIECE =
            PIECE_TYPES.register("settlement_piece", () -> (StructurePieceType.ContextlessType) SettlementPiece::new);

    private WastelineWorldgen() {
    }

    public static void register(IEventBus bus) {
        DENSITY_TYPES.register(bus);
        STRUCTURE_TYPES.register(bus);
        PIECE_TYPES.register(bus);
    }
}
