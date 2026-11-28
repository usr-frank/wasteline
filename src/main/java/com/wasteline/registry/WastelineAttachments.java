package com.wasteline.registry;

import java.util.function.Supplier;

import com.wasteline.WastelineMod;
import com.wasteline.body.BodyState;
import com.wasteline.lifecycle.LogoutBodies;
import com.wasteline.medical.DiseaseState;
import com.wasteline.medical.WoundState;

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

    /** Marks a vanilla mannequin as a logged-out survivor's body. Saved with the entity, server-only. */
    public static final Supplier<AttachmentType<LogoutBodies.BodyTag>> LOGOUT_BODY = ATTACHMENT_TYPES.register("logout_body",
            () -> AttachmentType.builder(() -> LogoutBodies.BodyTag.NONE)
                    .serialize(LogoutBodies.BodyTag.CODEC)
                    .build());

    /**
     * Wounds on the survivor. Saved, synced only to the owning player.
     */
    public static final Supplier<AttachmentType<WoundState>> WOUNDS = ATTACHMENT_TYPES.register("wounds",
            () -> AttachmentType.builder(WoundState::new)
                    .serialize(WoundState.CODEC)
                    .sync((holder, to) -> holder == to, WoundState.STREAM_CODEC)
                    .build());

    /**
     * Active diseases on the survivor. Saved, synced only to the owning player.
     */
    public static final Supplier<AttachmentType<DiseaseState>> DISEASES = ATTACHMENT_TYPES.register("diseases",
            () -> AttachmentType.builder(DiseaseState::new)
                    .serialize(DiseaseState.CODEC)
                    .sync((holder, to) -> holder == to, DiseaseState.STREAM_CODEC)
                    .build());

    private WastelineAttachments() {
    }

    public static void register(IEventBus modEventBus) {
        ATTACHMENT_TYPES.register(modEventBus);
    }
}
