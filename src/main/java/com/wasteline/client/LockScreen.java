package com.wasteline.client;

import com.wasteline.network.WastelinePayloads;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** Enter (or set) a gate lock's code. Digits only; the server checks the code. */
public final class LockScreen extends Screen {
    private final BlockPos pos;
    private final boolean set;
    private final int digits;
    private EditBox code;

    public LockScreen(BlockPos pos, boolean set, int digits) {
        super(Component.translatable(set ? "screen.wasteline.lock_set" : "screen.wasteline.lock_enter", digits));
        this.pos = pos;
        this.set = set;
        this.digits = digits;
    }

    @Override
    protected void init() {
        int cx = width / 2, cy = height / 2;
        code = new EditBox(font, cx - 40, cy - 10, 80, 20, Component.translatable("screen.wasteline.code"));
        code.setMaxLength(digits);
        code.setFilter(s -> s.chars().allMatch(Character::isDigit));
        addRenderableWidget(code);
        setInitialFocus(code);
        addRenderableWidget(Button.builder(Component.translatable(set ? "screen.wasteline.set" : "screen.wasteline.open"),
                b -> submit(false)).bounds(cx - 60, cy + 16, 58, 20).build());
        if (!set) {
            addRenderableWidget(Button.builder(Component.translatable("screen.wasteline.remove_lock"),
                    b -> submit(true)).bounds(cx + 2, cy + 16, 58, 20).build());
        }
    }

    private void submit(boolean remove) {
        String value = code.getValue();
        if (value.length() == digits) {
            ClientPacketDistributor.sendToServer(new WastelinePayloads.LockCode(pos, value, set, remove));
            onClose();
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        super.extractRenderState(g, mouseX, mouseY, partial);
        g.centeredText(font, title, width / 2, height / 2 - 30, 0xFFFFFFFF);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
