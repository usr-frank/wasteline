package com.wasteline.base;

import org.jetbrains.annotations.Nullable;

import com.wasteline.network.WastelinePayloads;
import com.wasteline.registry.WastelineItems;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * A gate: a fence that opens once finished. Use a combination or code lock on a closed,
 * finished gate to fit it (you choose the code); a locked gate asks for the code to open.
 * Sneak and enter the right code to take the lock off.
 */
public class GateBlock extends BasePartBlock implements EntityBlock {
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;

    public GateBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(OPEN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(OPEN);
    }

    @Override
    protected boolean passable(BlockState state) {
        return super.passable(state) || state.getValue(OPEN);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GateBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        int digits = lockDigits(stack);
        if (digits == 0) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof GateBlockEntity gate) {
            if (state.getValue(STAGE) < FINISHED || state.getValue(OPEN)) {
                sp.sendSystemMessage(Component.translatable("message.wasteline.lock_needs_closed_gate"), true);
            } else if (gate.hasLock()) {
                sp.sendSystemMessage(Component.translatable("message.wasteline.already_locked"), true);
            } else {
                PacketDistributor.sendToPlayer(sp, new WastelinePayloads.OpenLockScreen(pos, true, digits));
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer sp)) {
            return InteractionResult.SUCCESS;
        }
        if (state.getValue(STAGE) < FINISHED) {
            return InteractionResult.PASS;
        }
        if (state.getValue(OPEN)) {
            setOpen(server, pos, state, false);
        } else if (server.getBlockEntity(pos) instanceof GateBlockEntity gate && gate.hasLock()) {
            PacketDistributor.sendToPlayer(sp, new WastelinePayloads.OpenLockScreen(pos, false, gate.digits()));
        } else {
            setOpen(server, pos, state, true);
        }
        return InteractionResult.SUCCESS;
    }

    public static void setOpen(ServerLevel level, BlockPos pos, BlockState state, boolean open) {
        level.setBlockAndUpdate(pos, state.setValue(OPEN, open));
        level.playSound(null, pos, open ? SoundEvents.FENCE_GATE_OPEN : SoundEvents.FENCE_GATE_CLOSE,
                SoundSource.BLOCKS, 1f, 0.9f);
        BaseLedger.get(level).touchIfTracked(pos, level.getGameTime());
    }

    /** 3 for a combination lock, 4 for a code lock, 0 if the item is not a lock. */
    public static int lockDigits(ItemStack stack) {
        if (stack.is(WastelineItems.COMBINATION_LOCK.get())) return 3;
        if (stack.is(WastelineItems.CODE_LOCK.get())) return 4;
        return 0;
    }
}
