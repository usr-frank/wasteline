package com.wasteline.compat.tacz;

import java.lang.reflect.Method;

import com.wasteline.WastelineMod;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Optional bridge to the TaCZ gun mod (TaCZ Renovated port, mod id "tacz"). WASTELINE does not
 * compile against TaCZ: when TaCZ is present, its events are looked up by name and handled
 * through their public getters, so the mod runs normally without it.
 *
 * <p>Verified against TaCZ_Renovated source, branch 26.1.2 (see docs/DECISIONS.md):
 * {@code com.tacz.guns.api.event.common.GunShootEvent} (one per trigger pull, cancellable) and
 * {@code GunFireEvent} (one per round), both posted on {@code NeoForge.EVENT_BUS} on the server,
 * with {@code getShooter()} and {@code getGunItemStack()}.
 */
public final class TaczCompat {
    public static final String MOD_ID = "tacz";
    private static final String SHOOT_EVENT = "com.tacz.guns.api.event.common.GunShootEvent";
    private static final String FIRE_EVENT = "com.tacz.guns.api.event.common.GunFireEvent";

    private TaczCompat() {
    }

    public static boolean present() {
        return ModList.get() != null && ModList.get().isLoaded(MOD_ID);
    }

    /** Called from the mod constructor. Does nothing unless TaCZ is installed. */
    public static void init() {
        if (!present()) {
            return;
        }
        try {
            listen(SHOOT_EVENT, TaczCompat::onTriggerPull);
            listen(FIRE_EVENT, TaczCompat::onRoundFired);
            WastelineMod.LOGGER.info("TaCZ found: gunshots now draw infected, guns wear and can jam");
        } catch (ReflectiveOperationException | ClassCastException e) {
            WastelineMod.LOGGER.error("TaCZ is installed but its gun events could not be found; gun compat is off", e);
        }
    }

    private interface Handler {
        void handle(Event event, LivingEntity shooter, ItemStack gun);
    }

    @SuppressWarnings("unchecked")
    private static void listen(String className, Handler handler) throws ReflectiveOperationException {
        Class<? extends Event> type = (Class<? extends Event>) Class.forName(className);
        Method shooter = type.getMethod("getShooter");
        Method gun = type.getMethod("getGunItemStack");
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, type, event -> {
            try {
                if (shooter.invoke(event) instanceof LivingEntity s && !s.level().isClientSide()
                        && gun.invoke(event) instanceof ItemStack g) {
                    handler.handle(event, s, g);
                }
            } catch (ReflectiveOperationException e) {
                WastelineMod.LOGGER.debug("TaCZ event handling failed", e);
            }
        });
    }

    /** A worn gun can jam: the trigger pull is cancelled with a click. */
    private static void onTriggerPull(Event event, LivingEntity shooter, ItemStack gun) {
        if (event instanceof ICancellableEvent c && Gunfire.jams(gun, shooter.getRandom())) {
            c.setCanceled(true);
            shooter.level().playSound(null, shooter.getX(), shooter.getY(), shooter.getZ(),
                    SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.8f, 1.6f);
            if (shooter instanceof ServerPlayer p) {
                p.sendSystemMessage(Component.translatable("message.wasteline.gun_jammed"), true);
            }
        }
    }

    private static void onRoundFired(Event event, LivingEntity shooter, ItemStack gun) {
        if (shooter.level() instanceof ServerLevel level) {
            Gunfire.onShot(level, shooter, gun, shooter.getRandom());
        }
    }
}
