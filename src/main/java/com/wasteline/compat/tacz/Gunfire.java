package com.wasteline.compat.tacz;

import com.wasteline.config.WastelineConfig;
import com.wasteline.gear.ItemCondition;
import com.wasteline.infected.Infected;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * What a gunshot does in WASTELINE, independent of which gun mod fired it: the noise
 * draws infected, the gun slowly wears, and a worn gun can jam. The TaCZ bridge calls these.
 */
public final class Gunfire {
    private Gunfire() {
    }

    /** A shot was fired: alert infected within the gunshot noise radius and maybe wear the gun. */
    public static int onShot(ServerLevel level, LivingEntity shooter, ItemStack gun, RandomSource random) {
        if (shooter instanceof Player p && (p.isCreative() || p.isSpectator())) {
            return 0;
        }
        int heard = Infected.alertNear(level, shooter.blockPosition(), WastelineConfig.GUNSHOT_NOISE.get());
        if (!gun.isEmpty() && random.nextDouble() < WastelineConfig.GUN_WEAR_CHANCE_PER_SHOT.get()) {
            ItemCondition.set(gun, ItemCondition.of(gun) - 1);
        }
        return heard;
    }

    /** Chance that pulling the trigger jams, from the gun's condition state. */
    public static double jamChance(ItemStack gun) {
        String state = ItemCondition.stateOf(gun).name().toLowerCase(java.util.Locale.ROOT);
        for (String entry : WastelineConfig.GUN_JAM_CHANCE.get()) {
            String[] p = entry.split(":");
            if (p.length == 2 && p[0].trim().equals(state)) {
                try {
                    return Math.clamp(Double.parseDouble(p[1].trim()), 0.0, 1.0);
                } catch (NumberFormatException e) {
                    return 0.0;
                }
            }
        }
        return 0.0;
    }

    /** True if this trigger pull jams. */
    public static boolean jams(ItemStack gun, RandomSource random) {
        double chance = jamChance(gun);
        return chance > 0 && random.nextDouble() < chance;
    }
}
