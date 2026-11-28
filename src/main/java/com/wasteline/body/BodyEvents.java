package com.wasteline.body;

import com.wasteline.WastelineMod;
import com.wasteline.registry.WastelineAttachments;
import com.wasteline.registry.WastelineDataMaps.Nutrition;

import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Wires the body rules into game events. Runs on both sides only where noted; rules run on the server. */
@EventBusSubscriber(modid = WastelineMod.MOD_ID)
public final class BodyEvents {
    /** Damage types that must not cost blood or add shock (our own deaths, starvation, /kill, the void). */
    public static final TagKey<DamageType> NO_BODY_EFFECT =
            TagKey.create(Registries.DAMAGE_TYPE, WastelineMod.id("no_body_effect"));

    /** Config snapshot, refreshed once per server tick instead of once per player tick. */
    private static BodyParams params;

    private BodyEvents() {
    }

    public static BodyParams params() {
        if (params == null) {
            params = BodyParams.fromConfig();
        }
        return params;
    }

    private static boolean runsBody(Player player) {
        return player.isAlive() && !player.isCreative() && !player.isSpectator();
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Pre event) {
        params = BodyParams.fromConfig();
    }

    @SubscribeEvent
    static void onPlayerTickPre(PlayerTickEvent.Pre event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            FoodRules.pinVanillaFood(player.getFoodData());
        } else if (event.getEntity().getData(WastelineAttachments.BODY).isExhausted()) {
            // Client side: sprinting is client-driven, so the local player stops itself.
            event.getEntity().setSprinting(false);
        }
    }

    @SubscribeEvent
    static void onPlayerTickPost(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        FoodRules.pinVanillaFood(player.getFoodData());
        if (runsBody(player)) {
            BodyRules.tick(player, player.getData(WastelineAttachments.BODY), params());
        }
    }

    @SubscribeEvent
    static void onDamaged(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && runsBody(player)
                && !event.getSource().is(NO_BODY_EFFECT)) {
            BodyRules.onDamaged(player, player.getData(WastelineAttachments.BODY), params(), event.getInflictedDamage());
        }
    }

    @SubscribeEvent
    static void onConsumed(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !runsBody(player)) {
            return;
        }
        Nutrition n = FoodRules.nutritionOf(event.getItem());
        if (n != null) {
            BodyState s = player.getData(WastelineAttachments.BODY);
            if (FoodRules.consume(s, params(), n)) {
                FoodRules.vomitEffects(player);
            }
            player.syncData(WastelineAttachments.BODY);
        }
    }

    @SubscribeEvent
    static void onJump(LivingEvent.LivingJumpEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && runsBody(player)) {
            StaminaRules.onJump(player.getData(WastelineAttachments.BODY), params());
        }
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            // Attribute modifiers are transient; restore the knocked-out state after a relog.
            BodyRules.setKnockedOutModifiers(player, player.getData(WastelineAttachments.BODY).isUnconscious());
        }
    }

    // An unconscious survivor can't act. These fire on both sides; the client has the owner's synced state.
    @SubscribeEvent
    static void onRightClickBlock(PlayerInteractEvent.RightClickBlock e) { cancelIfOut(e.getEntity(), e); }
    @SubscribeEvent
    static void onRightClickItem(PlayerInteractEvent.RightClickItem e) { cancelIfOut(e.getEntity(), e); }
    @SubscribeEvent
    static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock e) { cancelIfOut(e.getEntity(), e); }
    @SubscribeEvent
    static void onEntityInteract(PlayerInteractEvent.EntityInteract e) { cancelIfOut(e.getEntity(), e); }
    @SubscribeEvent
    static void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific e) { cancelIfOut(e.getEntity(), e); }
    @SubscribeEvent
    static void onAttack(AttackEntityEvent e) { cancelIfOut(e.getEntity(), e); }

    private static void cancelIfOut(Player player, ICancellableEvent event) {
        if (player.getData(WastelineAttachments.BODY).isUnconscious()) {
            event.setCanceled(true);
        }
    }
}
