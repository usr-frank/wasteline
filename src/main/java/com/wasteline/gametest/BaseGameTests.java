package com.wasteline.gametest;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import com.wasteline.base.BaseEvents;
import com.wasteline.base.BaseLedger;
import com.wasteline.base.BasePartBlock;
import com.wasteline.base.GateBlock;
import com.wasteline.base.GateBlockEntity;
import com.wasteline.base.LockRules;
import com.wasteline.config.WastelineConfig;
import com.wasteline.registry.WastelineBlocks;
import com.wasteline.registry.WastelineItems;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.util.FakePlayer;

/** Phase 7 GameTests: decay and flag territory, locks, building stages, raid windows. */
final class BaseGameTests {
    private BaseGameTests() {
    }

    static void registerAll() {
        WastelineGameTests.test("unmaintained_base_decays", BaseGameTests::unmaintainedDecays);
        WastelineGameTests.test("raised_flag_protects_base", BaseGameTests::flagProtects);
        WastelineGameTests.test("untouched_storage_decays", BaseGameTests::storageDecays);
        WastelineGameTests.test("code_lock_freezes_after_wrong_codes", BaseGameTests::lockFreezes);
        WastelineGameTests.test("building_needs_planks_and_nails", BaseGameTests::buildingNeedsMaterials);
        WastelineGameTests.test("raid_windows", BaseGameTests::raidWindows);
        WastelineGameTests.test("open_gate_lets_you_through", BaseGameTests::gateCollision);
    }

    /** Short lifetimes: parts 100 ticks, storage 100, flag protection 200, territory 10 blocks. */
    private static final BaseLedger.Lifetimes L = new BaseLedger.Lifetimes(100, 100, 200, 10);

    private static BlockPos fence(GameTestHelper h, BlockPos rel) {
        BlockPos pos = h.absolutePos(rel);
        h.getLevel().setBlockAndUpdate(pos, WastelineBlocks.FENCE.get().defaultBlockState().setValue(BasePartBlock.STAGE, 3));
        return pos;
    }

    private static void unmaintainedDecays(GameTestHelper h) {
        BlockPos pos = fence(h, new BlockPos(1, 1, 1));
        BaseLedger ledger = new BaseLedger();
        long t0 = 1000;
        ledger.touch(pos, BaseLedger.Kind.PART, t0);
        h.assertTrue(BaseEvents.decayTick(h.getLevel(), ledger, t0 + L.part(), L, 100) == 0, "not yet decayed at its lifetime");
        h.assertTrue(h.getLevel().getBlockState(pos).is(WastelineBlocks.FENCE.get()), "the fence still stands");
        h.assertTrue(BaseEvents.decayTick(h.getLevel(), ledger, t0 + L.part() + 1, L, 100) == 1, "decays after its lifetime");
        h.assertTrue(h.getLevel().getBlockState(pos).isAir(), "the decayed fence is gone");
        h.succeed();
    }

    private static void flagProtects(GameTestHelper h) {
        BlockPos pos = fence(h, new BlockPos(1, 1, 1));
        BlockPos flag = h.absolutePos(new BlockPos(1, 1, 2));
        h.getLevel().setBlockAndUpdate(flag, WastelineBlocks.FLAGPOLE.get().defaultBlockState());
        BaseLedger ledger = new BaseLedger();
        long t0 = 1000;
        ledger.touch(pos, BaseLedger.Kind.PART, t0);
        ledger.touch(flag, BaseLedger.Kind.FLAG, t0 + 50);
        BaseEvents.decayTick(h.getLevel(), ledger, t0 + L.part() + 20, L, 100);
        h.assertTrue(h.getLevel().getBlockState(pos).is(WastelineBlocks.FENCE.get()), "a recently raised flag protects the fence");
        BaseEvents.decayTick(h.getLevel(), ledger, t0 + 50 + L.flag() + 1, L, 100);
        h.assertTrue(h.getLevel().getBlockState(pos).isAir(), "once the flag is old, the unmaintained fence decays");
        h.getLevel().removeBlock(flag, false);
        h.succeed();
    }

    private static void storageDecays(GameTestHelper h) {
        BlockPos pos = h.absolutePos(new BlockPos(1, 1, 1));
        h.getLevel().setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
        ((Container) h.getLevel().getBlockEntity(pos)).setItem(0, new ItemStack(Items.DIAMOND));
        BaseLedger ledger = new BaseLedger();
        ledger.touch(pos, BaseLedger.Kind.STORAGE, 1000);
        ledger.touchIfTracked(pos, 1050); // opened once
        BaseEvents.decayTick(h.getLevel(), ledger, 1050 + L.storage(), L, 100);
        h.assertTrue(h.getLevel().getBlockState(pos).is(Blocks.CHEST), "opening a stash resets its lifetime");
        BaseEvents.decayTick(h.getLevel(), ledger, 1050 + L.storage() + 1, L, 100);
        h.assertTrue(h.getLevel().getBlockState(pos).isAir(), "an untouched stash decays with its contents");
        h.succeed();
    }

    private static void lockFreezes(GameTestHelper h) {
        BlockPos pos = h.absolutePos(new BlockPos(1, 1, 1));
        h.getLevel().setBlockAndUpdate(pos, WastelineBlocks.GATE.get().defaultBlockState().setValue(BasePartBlock.STAGE, 3));
        GateBlockEntity gate = (GateBlockEntity) h.getLevel().getBlockEntity(pos);
        gate.fitLock("2468", 4);
        int max = WastelineConfig.LOCK_MAX_ATTEMPTS.get();
        long freeze = WastelineConfig.LOCK_FREEZE_SECONDS.get() * 20L;
        long t = 5000;
        for (int i = 1; i < max; i++) {
            h.assertTrue(gate.tryCode("0000", t, max, freeze) == LockRules.Result.WRONG, "wrong code " + i);
        }
        h.assertTrue(gate.tryCode("0000", t, max, freeze) == LockRules.Result.NOW_FROZEN, "the last wrong code freezes the lock");
        h.assertTrue(gate.tryCode("2468", t + freeze - 1, max, freeze) == LockRules.Result.FROZEN,
                "while frozen even the right code fails");
        h.assertTrue(gate.tryCode("2468", t + freeze, max, freeze) == LockRules.Result.OPENED,
                "after " + WastelineConfig.LOCK_FREEZE_SECONDS.get() + " s the right code opens it");
        h.assertTrue(WastelineConfig.LOCK_FREEZE_SECONDS.get() == 30 && max == 3, "defaults: 3 wrong codes, 30 s freeze");
        h.getLevel().removeBlock(pos, false);
        h.succeed();
    }

    private static void buildingNeedsMaterials(GameTestHelper h) {
        FakePlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "test-builder"));
        h.assertFalse(BasePartBlock.takeMaterials(p.getInventory(), false), "no planks or nails, no building");
        p.getInventory().add(new ItemStack(Items.OAK_PLANKS, WastelineConfig.PLANKS_PER_STAGE.get()));
        p.getInventory().add(new ItemStack(WastelineItems.NAILS.get(), WastelineConfig.NAILS_PER_STAGE.get()));
        h.assertTrue(BasePartBlock.takeMaterials(p.getInventory(), false), "with the materials, a stage can be built");
        h.assertFalse(BasePartBlock.takeMaterials(p.getInventory(), false), "the materials were used up");
        p.discard();
        h.succeed();
    }

    private static void raidWindows(GameTestHelper h) {
        LocalDateTime sat19 = LocalDateTime.of(2026, 11, 28, 19, 0); // a Saturday
        LocalDateTime fri19 = sat19.minusDays(1);
        h.assertTrue(LockRules.raidAllowed(List.of(), fri19), "no windows: raiding always allowed");
        h.assertTrue(LockRules.raidAllowed(List.of("SAT 18-23"), sat19), "inside the window");
        h.assertFalse(LockRules.raidAllowed(List.of("SAT 18-23"), fri19), "wrong day");
        h.assertTrue(LockRules.raidAllowed(List.of("ALL 22-2"), sat19.withHour(1)), "windows can cross midnight");
        h.assertFalse(LockRules.raidAllowed(List.of("ALL 22-2"), sat19), "outside a midnight window");
        h.succeed();
    }

    private static void gateCollision(GameTestHelper h) {
        BlockPos pos = h.absolutePos(new BlockPos(1, 1, 1));
        BlockState closed = WastelineBlocks.GATE.get().defaultBlockState().setValue(BasePartBlock.STAGE, 3);
        BlockState open = closed.setValue(GateBlock.OPEN, true);
        double closedVolume = volume(closed.getCollisionShape(h.getLevel(), pos, CollisionContext.empty()));
        double openVolume = volume(open.getCollisionShape(h.getLevel(), pos, CollisionContext.empty()));
        h.assertTrue(openVolume < closedVolume * 0.5, "an open gate leaves the doorway clear");
        h.assertTrue(closed.getCollisionShape(h.getLevel(), pos, CollisionContext.empty()).max(net.minecraft.core.Direction.Axis.Y) > 1.0,
                "a finished fence or gate is too tall to jump");
        h.succeed();
    }

    private static double volume(net.minecraft.world.phys.shapes.VoxelShape s) {
        double[] v = {0};
        s.forAllBoxes((x0, y0, z0, x1, y1, z1) -> v[0] += (x1 - x0) * (y1 - y0) * (z1 - z0));
        return v[0];
    }
}
