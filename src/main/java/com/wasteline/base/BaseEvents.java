package com.wasteline.base;

import java.time.LocalDateTime;

import com.wasteline.WastelineMod;
import com.wasteline.config.WastelineConfig;
import com.wasteline.network.WastelinePayloads;
import com.wasteline.registry.WastelineItems;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Locks, decay of untended bases and storage, and raid tools. Overworld only. */
@EventBusSubscriber(modid = WastelineMod.MOD_ID)
public final class BaseEvents {
    private BaseEvents() {
    }

    public static BaseLedger.Lifetimes lifetimes() {
        return new BaseLedger.Lifetimes(WastelineConfig.BASE_PART_LIFETIME_SECONDS.get() * 20L,
                WastelineConfig.STORAGE_LIFETIME_SECONDS.get() * 20L, WastelineConfig.FLAG_REFRESH_SECONDS.get() * 20L,
                WastelineConfig.TERRITORY_RADIUS.get());
    }

    // ------------------------------------------------------------ locks

    /** A code typed into the lock screen. Everything is re-checked here. */
    public static void onLockCode(ServerPlayer player, WastelinePayloads.LockCode msg) {
        ServerLevel level = player.level();
        BlockPos pos = msg.pos();
        if (player.distanceToSqr(pos.getCenter()) > 36 || !(level.getBlockEntity(pos) instanceof GateBlockEntity gate)) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        if (msg.set()) {
            ItemStack lock = player.getMainHandItem();
            int digits = GateBlock.lockDigits(lock);
            if (digits == 0 || gate.hasLock() || !LockRules.validCode(msg.code(), digits)) {
                return;
            }
            gate.fitLock(msg.code(), digits);
            if (!player.isCreative()) {
                lock.shrink(1);
            }
            level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1f, 1f);
            player.sendSystemMessage(Component.translatable("message.wasteline.lock_fitted"), true);
            return;
        }
        if (!gate.hasLock()) {
            return;
        }
        LockRules.Result r = gate.tryCode(msg.code(), level.getGameTime(), WastelineConfig.LOCK_MAX_ATTEMPTS.get(),
                WastelineConfig.LOCK_FREEZE_SECONDS.get() * 20L);
        switch (r) {
            case OPENED -> {
                if (msg.remove()) {
                    ItemStack back = new ItemStack(gate.digits() == 3 ? WastelineItems.COMBINATION_LOCK.get() : WastelineItems.CODE_LOCK.get());
                    gate.removeLock();
                    if (!player.getInventory().add(back)) {
                        player.drop(back, false);
                    }
                    player.sendSystemMessage(Component.translatable("message.wasteline.lock_removed"), true);
                } else if (state.getBlock() instanceof GateBlock) {
                    GateBlock.setOpen(level, pos, state, true);
                }
            }
            case WRONG -> {
                level.playSound(null, pos, SoundEvents.DISPENSER_FAIL, SoundSource.BLOCKS, 0.7f, 1.4f);
                player.sendSystemMessage(Component.translatable("message.wasteline.wrong_code"), true);
            }
            case NOW_FROZEN, FROZEN -> player.sendSystemMessage(Component.translatable("message.wasteline.lock_frozen",
                    WastelineConfig.LOCK_FREEZE_SECONDS.get()), true);
        }
    }

    // ------------------------------------------------------------ tracking

    private static boolean isStorage(BlockState s) {
        return s.is(Blocks.CHEST) || s.is(Blocks.TRAPPED_CHEST) || s.is(Blocks.BARREL);
    }

    @SubscribeEvent
    static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof Player)) {
            return;
        }
        BlockState s = event.getPlacedBlock();
        if (s.getBlock() instanceof BasePartBlock || s.getBlock() instanceof FlagpoleBlock) {
            BaseLedger.get(level).touch(event.getPos(), BaseLedger.Kind.PART, level.getGameTime());
        } else if (isStorage(s) && WastelineConfig.STORAGE_LIFETIME_SECONDS.get() > 0) {
            BaseLedger.get(level).touch(event.getPos(), BaseLedger.Kind.STORAGE, level.getGameTime());
        }
    }

    @SubscribeEvent
    static void onBreak(net.neoforged.neoforge.event.level.block.BreakBlockEvent event) {
        if (event.getLevel() instanceof ServerLevel level) {
            BaseLedger.get(level).forget(event.getPos());
        }
    }

    /** Opening a stash or using a base part keeps it alive. */
    @SubscribeEvent
    static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel() instanceof ServerLevel level) {
            BaseLedger.get(level).touchIfTracked(event.getPos(), level.getGameTime());
        }
    }

    // ------------------------------------------------------------ decay

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        decayTick(level, BaseLedger.get(level), level.getGameTime(), lifetimes(), WastelineConfig.DECAY_CHECKS_PER_TICK.get());
    }

    /** Checks a slice of tracked positions and removes what decayed. Returns how many decayed. */
    public static int decayTick(ServerLevel level, BaseLedger ledger, long now, BaseLedger.Lifetimes l, int checks) {
        int decayed = 0;
        for (BaseLedger.Entry e : ledger.nextBatch(checks)) {
            if (!level.isLoaded(e.pos())) {
                continue;
            }
            BlockState s = level.getBlockState(e.pos());
            boolean stillThere = switch (e.kind()) {
                case STORAGE -> isStorage(s);
                case PART, FLAG -> s.getBlock() instanceof BasePartBlock || s.getBlock() instanceof FlagpoleBlock;
            };
            if (!stillThere) {
                ledger.forget(e.pos());
            } else if (ledger.decayed(e, now, l)) {
                if (level.getBlockEntity(e.pos()) instanceof Container c) {
                    c.clearContent(); // decayed stashes are lost, as in the genre
                }
                level.removeBlock(e.pos(), false);
                ledger.forget(e.pos());
                decayed++;
            }
        }
        return decayed;
    }

    // ------------------------------------------------------------ raid tools

    @SubscribeEvent
    static void onRaidTool(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ItemStack tool = event.getItem();
        boolean sledge = tool.is(WastelineItems.SLEDGEHAMMER.get());
        boolean saw = tool.is(WastelineItems.HACKSAW.get());
        if (!sledge && !saw) {
            return;
        }
        // The use consumed the tool; give it back, worn by one use if it did something.
        ItemStack back = tool.copyWithCount(1);
        boolean worked = false;
        if (!LockRules.raidAllowed(WastelineConfig.RAID_WINDOWS.get(), LocalDateTime.now())) {
            player.sendSystemMessage(Component.translatable("message.wasteline.raid_closed"), true);
        } else if (player.pick(player.blockInteractionRange(), 1f, false) instanceof BlockHitResult hit
                && hit.getType() == HitResult.Type.BLOCK) {
            ServerLevel level = player.level();
            BlockPos pos = hit.getBlockPos();
            BlockState state = level.getBlockState(pos);
            if (sledge && state.getBlock() instanceof BasePartBlock) {
                BasePartBlock.lowerStage(level, pos, state);
                worked = true;
            } else if (saw && level.getBlockEntity(pos) instanceof GateBlockEntity gate && gate.hasLock()) {
                gate.removeLock();
                level.playSound(null, pos, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 1f, 1f);
                worked = true;
            }
        }
        if (worked && !player.isCreative()) {
            back.setDamageValue(back.getDamageValue() + 1);
            if (back.getDamageValue() >= back.getMaxDamage()) {
                back = ItemStack.EMPTY;
            }
        }
        event.setResultStack(back);
    }
}
