package com.wasteline.registry;

import java.util.function.Supplier;

import com.wasteline.WastelineMod;
import com.wasteline.body.BodyState;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class WastelineAttachments {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, WastelineMod.MOD_ID);

    /**
     * Body stats. Saved, synced only to the owning player, and deliberately NOT
     * copied on death (no copyOnDeath): a respawn is a fresh survivor.
     */
    public static final Supplier<AttachmentType<BodyState>> BODY = ATTACHMENT_TYPES.register("body",
            () -> AttachmentType.builder(BodyState::new)
                    .serialize(BodyState.CODEC)
                    .sync((holder, to) -> holder == to, BodyState.STREAM_CODEC)
                    .build());

    private WastelineAttachments() {
    }

    public static void register(IEventBus modEventBus) {
        ATTACHMENT_TYPES.register(modEventBus);
    }
}
