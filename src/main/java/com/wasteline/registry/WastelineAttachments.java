package com.wasteline.registry;

import java.util.function.Supplier;

import com.wasteline.WastelineMod;
import com.wasteline.body.BodyState;
import com.wasteline.climate.ClimateState;
import com.wasteline.lifecycle.LogoutBodies;
import com.wasteline.medical.MedicalState;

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

    /** Wounds, fracture, medication, diseases and blood type. Saved, owner-synced, NOT copied on death. */
    public static final Supplier<AttachmentType<MedicalState>> MEDICAL = ATTACHMENT_TYPES.register("medical",
            () -> AttachmentType.builder(MedicalState::new)
                    .serialize(MedicalState.CODEC)
                    .sync((holder, to) -> holder == to, MedicalState.STREAM_CODEC)
                    .build());

    /** Body heat and skin wetness. Saved, owner-synced, NOT copied on death. */
    public static final Supplier<AttachmentType<ClimateState>> CLIMATE = ATTACHMENT_TYPES.register("climate",
            () -> AttachmentType.builder(ClimateState::new)
                    .serialize(ClimateState.CODEC)
                    .sync((holder, to) -> holder == to, ClimateState.STREAM_CODEC)
                    .build());

    /** Marks an item entity as Scarcity Engine loot (type and despawn time). Saved with the entity. */
    public static final Supplier<AttachmentType<com.wasteline.scarcity.ScarcityEvents.LootTag>> LOOT = ATTACHMENT_TYPES.register("loot",
            () -> AttachmentType.builder(() -> com.wasteline.scarcity.ScarcityEvents.LootTag.NONE)
                    .serialize(com.wasteline.scarcity.ScarcityEvents.LootTag.CODEC)
                    .build());

    private WastelineAttachments() {
    }

    public static void register(IEventBus modEventBus) {
        ATTACHMENT_TYPES.register(modEventBus);
    }
}
