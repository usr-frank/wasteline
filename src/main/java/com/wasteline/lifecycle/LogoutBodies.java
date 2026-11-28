package com.wasteline.lifecycle;

import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.wasteline.WastelineMod;
import com.wasteline.config.WastelineConfig;
import com.wasteline.registry.WastelineAttachments;

import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.ResolvableProfile;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * When a survivor logs out, their body stays in the world for a while as a
 * vanilla mannequin wearing their skin. Kill it and the survivor logs back in
 * dead, dropping everything where they stood. Combat-logging doesn't save you.
 *
 * <p>The body holds no items (nothing to duplicate); the loot drops through a
 * normal death when the owner returns.
 */
@EventBusSubscriber(modid = WastelineMod.MOD_ID)
public final class LogoutBodies {
    public static final ResourceKey<DamageType> KILLED_WHILE_AWAY =
            ResourceKey.create(Registries.DAMAGE_TYPE, WastelineMod.id("killed_while_away"));

    /** Marks a mannequin as someone's logout body. Saved with the entity. */
    public record BodyTag(UUID owner, long expiresAtGameTime) {
        public static final BodyTag NONE = new BodyTag(new UUID(0, 0), 0L);
        public static final com.mojang.serialization.MapCodec<BodyTag> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                UUIDUtil.CODEC.fieldOf("owner").forGetter(BodyTag::owner),
                Codec.LONG.fieldOf("expires_at").forGetter(BodyTag::expiresAtGameTime)
        ).apply(i, BodyTag::new));
    }

    private LogoutBodies() {
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        MinecraftServer server = player.level().getServer();
        int seconds = WastelineConfig.LOGOUT_BODY_SECONDS.get();
        if (seconds <= 0 || !server.isRunning() || !player.isAlive() || player.isCreative() || player.isSpectator()) {
            return;
        }
        spawnBody(player, seconds);
    }

    /** Spawns the body. Package-visible for GameTests. */
    static Entity spawnBody(ServerPlayer player, int seconds) {
        ServerLevel level = player.level();
        CompoundTag tag = new CompoundTag();
        tag.putString("id", "minecraft:mannequin");
        ResolvableProfile.CODEC.encodeStart(NbtOps.INSTANCE, ResolvableProfile.createResolved(player.getGameProfile()))
                .ifSuccess(profile -> tag.put("profile", profile));
        tag.putBoolean("immovable", true);
        tag.putBoolean("hide_description", true);

        Entity body = EntityType.loadEntityRecursive(tag, level, EntitySpawnReason.EVENT, e -> {
            e.snapTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0f);
            return e;
        });
        if (body == null) {
            WastelineMod.LOGGER.warn("Could not create a logout body for {}", player.getGameProfile().name());
            return null;
        }
        if (body instanceof LivingEntity living) {
            living.setHealth(Math.min(living.getMaxHealth(), player.getHealth()));
        }
        body.setCustomName(Component.literal(player.getGameProfile().name()));
        body.setData(WastelineAttachments.LOGOUT_BODY,
                new BodyTag(player.getUUID(), level.getGameTime() + seconds * 20L));
        level.addFreshEntity(body);
        LogoutBodyLedger.get(level.getServer()).putBody(player.getUUID(), body.getUUID());
        return body;
    }

    private static BodyTag tagOf(Entity entity) {
        if (entity.getType() != EntityType.MANNEQUIN || !entity.hasData(WastelineAttachments.LOGOUT_BODY)) {
            return null;
        }
        return entity.getData(WastelineAttachments.LOGOUT_BODY);
    }

    @SubscribeEvent
    static void onBodyTick(EntityTickEvent.Post event) {
        Entity entity = event.getEntity();
        if (entity.level() instanceof ServerLevel level) {
            BodyTag tag = tagOf(entity);
            if (tag != null && level.getGameTime() >= tag.expiresAtGameTime()) {
                LogoutBodyLedger.get(level.getServer()).forgetBody(tag.owner(), entity.getUUID());
                entity.discard();
            }
        }
    }

    @SubscribeEvent
    static void onBodyDeath(LivingDeathEvent event) {
        if (event.getEntity().level() instanceof ServerLevel level) {
            BodyTag tag = tagOf(event.getEntity());
            if (tag != null) {
                LogoutBodyLedger ledger = LogoutBodyLedger.get(level.getServer());
                ledger.forgetBody(tag.owner(), event.getEntity().getUUID());
                ledger.markKilled(tag.owner());
            }
        }
    }

    /** A body never drops anything itself. */
    @SubscribeEvent
    static void onBodyDrops(LivingDropsEvent event) {
        if (tagOf(event.getEntity()) != null) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        MinecraftServer server = player.level().getServer();
        LogoutBodyLedger ledger = LogoutBodyLedger.get(server);
        UUID bodyId = ledger.takeBody(player.getUUID());
        if (bodyId != null) {
            for (ServerLevel level : server.getAllLevels()) {
                Entity body = level.getEntity(bodyId);
                if (body != null) {
                    body.discard();
                }
            }
        }
        if (ledger.takeKilled(player.getUUID()) && player.isAlive()) {
            player.hurtServer(player.level(), player.damageSources().source(KILLED_WHILE_AWAY), Float.MAX_VALUE);
        }
    }
}
