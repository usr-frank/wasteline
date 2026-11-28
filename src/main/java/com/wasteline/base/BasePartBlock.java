package com.wasteline.base;

import org.jetbrains.annotations.Nullable;

import com.wasteline.config.WastelineConfig;
import com.wasteline.registry.WastelineItems;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A fence panel built in stages from a kit: 0 = frame (two posts), 1-2 = partly planked,
 * 3 = finished. Use a hammer with planks and nails in your inventory to build the next
 * stage; sneak with a hammer to take one stage down. Hands and tools can't break it; only
 * raid tools and decay can.
 */
public class BasePartBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 3);
    public static final int FINISHED = 3;

    public BasePartBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(STAGE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, STAGE);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection());
    }

    // ------------------------------------------------------------ shapes

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return shape(state, 16);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return shape(state, 24); // taller than it looks, like vanilla fences: you can't jump it
    }

    protected boolean passable(BlockState state) {
        return state.getValue(STAGE) == 0;
    }

    private VoxelShape shape(BlockState state, int height) {
        boolean alongX = state.getValue(FACING).getAxis() == Direction.Axis.Z;
        VoxelShape posts = alongX
                ? Shapes.or(Block.box(0, 0, 6, 2, height, 10), Block.box(14, 0, 6, 16, height, 10))
                : Shapes.or(Block.box(6, 0, 0, 10, height, 2), Block.box(6, 0, 14, 10, height, 16));
        if (passable(state)) {
            return posts;
        }
        int stage = state.getValue(STAGE);
        double top = stage >= FINISHED ? height : stage == 2 ? 12 : 8;
        VoxelShape panel = alongX ? Block.box(0, 0, 6.5, 16, top, 9.5) : Block.box(6.5, 0, 0, 9.5, top, 16);
        return Shapes.or(posts, panel);
    }

    // ------------------------------------------------------------ building

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(WastelineItems.HAMMER.get())) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (level instanceof ServerLevel server && player instanceof ServerPlayer sp) {
            if (player.isShiftKeyDown()) {
                dismantle(server, pos, state, sp, hand);
            } else {
                build(server, pos, state, sp, hand);
            }
        }
        return InteractionResult.SUCCESS;
    }

    private void build(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer player, InteractionHand hand) {
        int stage = state.getValue(STAGE);
        if (stage >= FINISHED) {
            return;
        }
        if (!takeMaterials(player.getInventory(), player.isCreative())) {
            player.sendSystemMessage(Component.translatable("message.wasteline.build_needs",
                    WastelineConfig.PLANKS_PER_STAGE.get(), WastelineConfig.NAILS_PER_STAGE.get()), true);
            return;
        }
        level.setBlockAndUpdate(pos, state.setValue(STAGE, stage + 1));
        player.getItemInHand(hand).hurtAndBreak(1, player, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
        level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1f, 0.8f);
        BaseLedger.get(level).touch(pos, BaseLedger.Kind.PART, level.getGameTime());
    }

    private void dismantle(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer player, InteractionHand hand) {
        if (this instanceof GateBlock && level.getBlockEntity(pos) instanceof GateBlockEntity gate
                && gate.hasLock() && !state.getValue(GateBlock.OPEN)) {
            player.sendSystemMessage(Component.translatable("message.wasteline.locked"), true);
            return;
        }
        lowerStage(level, pos, state);
        player.getItemInHand(hand).hurtAndBreak(1, player, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
        if (!player.isCreative()) {
            ItemStack refund = new ItemStack(net.minecraft.world.item.Items.OAK_PLANKS, Math.max(1, WastelineConfig.PLANKS_PER_STAGE.get() / 2));
            if (!player.getInventory().add(refund)) {
                player.drop(refund, false);
            }
        }
    }

    /** Takes one stage down; a bare frame is removed entirely. Used by dismantling and raid tools. */
    public static void lowerStage(ServerLevel level, BlockPos pos, BlockState state) {
        int stage = state.getValue(STAGE);
        level.playSound(null, pos, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 1f, 0.8f);
        if (stage == 0) {
            level.removeBlock(pos, false);
            BaseLedger.get(level).forget(pos);
        } else {
            BlockState lowered = state.setValue(STAGE, stage - 1);
            if (lowered.hasProperty(GateBlock.OPEN)) {
                lowered = lowered.setValue(GateBlock.OPEN, false);
            }
            level.setBlockAndUpdate(pos, lowered);
        }
    }

    /** Removes the planks and nails for one stage, if the inventory holds them. Public for tests. */
    public static boolean takeMaterials(Inventory inv, boolean creative) {
        if (creative) {
            return true;
        }
        int planks = WastelineConfig.PLANKS_PER_STAGE.get();
        int nails = WastelineConfig.NAILS_PER_STAGE.get();
        if (count(inv, true) < planks || count(inv, false) < nails) {
            return false;
        }
        remove(inv, true, planks);
        remove(inv, false, nails);
        return true;
    }

    private static boolean isMaterial(ItemStack s, boolean planks) {
        return planks ? s.is(ItemTags.PLANKS) : s.is(WastelineItems.NAILS.get());
    }

    private static int count(Inventory inv, boolean planks) {
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (isMaterial(inv.getItem(i), planks)) n += inv.getItem(i).getCount();
        }
        return n;
    }

    private static void remove(Inventory inv, boolean planks, int amount) {
        for (int i = 0; i < inv.getContainerSize() && amount > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (isMaterial(s, planks)) {
                int take = Math.min(amount, s.getCount());
                s.shrink(take);
                amount -= take;
            }
        }
    }
}
