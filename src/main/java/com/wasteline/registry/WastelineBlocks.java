package com.wasteline.registry;

import java.util.Set;
import java.util.function.Supplier;

import com.wasteline.WastelineMod;
import com.wasteline.base.BasePartBlock;
import com.wasteline.base.FlagpoleBlock;
import com.wasteline.base.GateBlock;
import com.wasteline.base.GateBlockEntity;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Base-building blocks. They can't be broken by hand or tools: only raid tools and decay remove them. */
public final class WastelineBlocks {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(WastelineMod.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, WastelineMod.MOD_ID);

    private static BlockBehaviour.Properties sturdy() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(-1f, 1200f)
                .sound(SoundType.WOOD).noOcclusion();
    }

    public static final DeferredBlock<BasePartBlock> FENCE = BLOCKS.registerBlock("fence", BasePartBlock::new, p -> sturdy());
    public static final DeferredBlock<GateBlock> GATE = BLOCKS.registerBlock("gate", GateBlock::new, p -> sturdy());
    public static final DeferredBlock<FlagpoleBlock> FLAGPOLE = BLOCKS.registerBlock("flagpole", FlagpoleBlock::new,
            p -> BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(-1f, 1200f).sound(SoundType.METAL).noOcclusion());

    public static final Supplier<BlockEntityType<GateBlockEntity>> GATE_ENTITY = BLOCK_ENTITIES.register("gate",
            () -> new BlockEntityType<>(GateBlockEntity::new, Set.of(GATE.get())));

    private WastelineBlocks() {
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
    }
}
