package com.wasteline.base;

import com.wasteline.config.WastelineConfig;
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
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A flagpole. Use a flag on it to raise one; afterwards use it (empty hand) to raise the flag
 * again. While the flag was raised recently, base parts and storage in its territory don't decay.
 */
public class FlagpoleBlock extends Block {
    public static final BooleanProperty RAISED = BooleanProperty.create("raised");
    private static final VoxelShape SHAPE = Block.box(6, 0, 6, 10, 16, 10);

    public FlagpoleBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(RAISED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(RAISED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(WastelineItems.FLAG.get()) || state.getValue(RAISED)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (level instanceof ServerLevel server && player instanceof ServerPlayer sp) {
            if (!sp.isCreative()) {
                stack.shrink(1);
            }
            server.setBlockAndUpdate(pos, state.setValue(RAISED, true));
            raise(server, pos, sp);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!state.getValue(RAISED)) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel server && player instanceof ServerPlayer sp) {
            raise(server, pos, sp);
        }
        return InteractionResult.SUCCESS;
    }

    private static void raise(ServerLevel level, BlockPos pos, ServerPlayer player) {
        BaseLedger.get(level).touch(pos, BaseLedger.Kind.FLAG, level.getGameTime());
        level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.BLOCKS, 1f, 0.7f);
        long days = WastelineConfig.FLAG_REFRESH_SECONDS.get() / 86400L;
        player.sendSystemMessage(Component.translatable("message.wasteline.flag_raised",
                WastelineConfig.TERRITORY_RADIUS.get(), days), true);
    }
}
