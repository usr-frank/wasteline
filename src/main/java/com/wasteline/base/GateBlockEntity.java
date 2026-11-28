package com.wasteline.base;

import com.wasteline.registry.WastelineBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** The lock on a gate: its code, digit count, and the wrong-code counter and freeze. Server-side only. */
public class GateBlockEntity extends BlockEntity {
    private String code = "";
    private int digits;
    private final LockRules.Attempts attempts = new LockRules.Attempts();

    public GateBlockEntity(BlockPos pos, BlockState state) {
        super(WastelineBlocks.GATE_ENTITY.get(), pos, state);
    }

    public boolean hasLock() { return digits > 0 && !code.isEmpty(); }
    public int digits() { return digits; }

    public void fitLock(String newCode, int lockDigits) {
        code = newCode;
        digits = lockDigits;
        attempts.failed = 0;
        attempts.frozenUntil = 0;
        setChanged();
    }

    public void removeLock() {
        code = "";
        digits = 0;
        setChanged();
    }

    public LockRules.Result tryCode(String input, long now, int maxAttempts, long freezeTicks) {
        LockRules.Result r = LockRules.attempt(code, input, attempts, now, maxAttempts, freezeTicks);
        setChanged();
        return r;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putString("code", code);
        output.putInt("digits", digits);
        output.putInt("failed", attempts.failed);
        output.putLong("frozen_until", attempts.frozenUntil);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        code = input.getStringOr("code", "");
        digits = input.getIntOr("digits", 0);
        attempts.failed = input.getIntOr("failed", 0);
        attempts.frozenUntil = input.getLongOr("frozen_until", 0L);
    }
}
