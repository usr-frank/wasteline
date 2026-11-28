package com.wasteline.hazard;

import java.util.List;

import com.wasteline.WastelineMod;
import com.wasteline.body.BodyState;
import com.wasteline.config.WastelineConfig;
import com.wasteline.medical.MedicalEvents;
import com.wasteline.medical.MedicalRules;
import com.wasteline.network.WastelinePayloads;
import com.wasteline.registry.WastelineAttachments;
import com.wasteline.registry.WastelineItems;

import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import top.theillusivec4.curios.api.CuriosApi;

/** Gas exposure, filter fitting, the dynamic gas scheduler with flares, and zone sync to clients. */
@EventBusSubscriber(modid = WastelineMod.MOD_ID)
public final class HazardEvents {
    private HazardEvents() {
    }

    // ------------------------------------------------------------ exposure

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 0
                || player.level().dimension() != net.minecraft.world.level.Level.OVERWORLD) {
            return;
        }
        ServerLevel level = player.level();
        long now = level.getGameTime();
        if (player.tickCount % 600 == 0) {
            sync(player, GasZones.get(level).all(now));
        }
        if (!player.isAlive() || player.isCreative() || player.isSpectator()
                || !GasRules.inGas(GasZones.get(level).all(now), player.getX(), player.getZ(), now)) {
            return;
        }
        exposeOneSecond(player);
    }

    /** One second in gas: the mask filter wears if fully protected; otherwise blood loss and poisoning. */
    public static boolean exposeOneSecond(ServerPlayer player) {
        ItemStack gloves = curio(player, "hands");
        ItemStack mask = curio(player, "face");
        boolean safe = GasRules.protectedBy(player.getItemBySlot(EquipmentSlot.HEAD), player.getItemBySlot(EquipmentSlot.CHEST),
                player.getItemBySlot(EquipmentSlot.LEGS), player.getItemBySlot(EquipmentSlot.FEET), gloves, mask);
        if (safe) {
            GasRules.wearFilter(mask, WastelineConfig.FILTER_WEAR.get().floatValue());
            return true;
        }
        BodyState body = player.getData(WastelineAttachments.BODY);
        body.setBlood(body.blood() - WastelineConfig.GAS_BLOOD_LOSS.get().floatValue());
        MedicalRules.expose(player.getData(WastelineAttachments.MEDICAL), MedicalEvents.params(),
                WastelineMod.id("gas_poisoning"), WastelineConfig.GAS_POISON_CHANCE.get(), player.getRandom());
        player.syncData(WastelineAttachments.BODY);
        return false;
    }

    private static ItemStack curio(ServerPlayer player, String slot) {
        return CuriosApi.getCuriosInventory(player).flatMap(h -> h.getStacksHandler(slot))
                .map(sh -> sh.getStacks().getSlots() > 0 ? sh.getStacks().getStackInSlot(0) : ItemStack.EMPTY)
                .orElse(ItemStack.EMPTY);
    }

    // ------------------------------------------------------------ filters

    /** Using a gas filter with a gas mask in the other hand fits a fresh filter. */
    @SubscribeEvent
    static void onFinish(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !event.getItem().is(WastelineItems.GAS_FILTER.get())) {
            return;
        }
        InteractionHand other = player.getUsedItemHand() == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        ItemStack mask = player.getItemInHand(other);
        if (mask.is(WastelineItems.GAS_MASK.get())) {
            mask.set(WastelineItems.FILTER_LIFE.get(), 100f);
            player.sendSystemMessage(Component.translatable("message.wasteline.filter_fitted"), true);
        } else {
            player.sendSystemMessage(Component.translatable("message.wasteline.filter_needs_mask"), true);
            ItemStack back = event.getResultStack();
            if (back.isEmpty()) {
                event.setResultStack(event.getItem().copyWithCount(1));
            } else {
                back.grow(1);
            }
        }
    }

    // ------------------------------------------------------------ dynamic gas

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        long now = level.getGameTime();
        GasZones zones = GasZones.get(level);
        boolean changed = zones.prune(now);
        if (WastelineConfig.DYNAMIC_GAS.get()) {
            if (zones.nextDynamicAt() == 0) {
                zones.setNextDynamicAt(now + randomDelay(level.getRandom(), WastelineConfig.DYNAMIC_GAS_INTERVAL.get()));
            } else if (now >= zones.nextDynamicAt()) {
                zones.setNextDynamicAt(now + randomDelay(level.getRandom(), WastelineConfig.DYNAMIC_GAS_INTERVAL.get()));
                GasRules.Zone z = startDynamicZone(level, now);
                changed |= z != null;
            }
            if (now % 100 == 0) {
                for (GasRules.Zone z : zones.dynamicZones()) {
                    if (z.phase(now) == GasRules.Phase.WARNING) {
                        flare(level, z);
                    }
                }
            }
        }
        if (changed) {
            List<GasRules.Zone> all = zones.all(now);
            level.players().forEach(p -> sync(p, all));
        }
    }

    /** Between half and 1.5 times the average interval, in ticks. */
    static long randomDelay(RandomSource r, int averageSeconds) {
        return (long) (averageSeconds * 20L * (0.5 + r.nextDouble()));
    }

    /** Creates a dynamic zone somewhere around the world spawn, with a warning phase first. */
    public static GasRules.Zone startDynamicZone(ServerLevel level, long now) {
        BlockPos spawn = level.getRespawnData().pos();
        int search = WastelineConfig.EVENT_SEARCH_RADIUS.get();
        RandomSource r = level.getRandom();
        int x = spawn.getX() + r.nextInt(2 * search + 1) - search;
        int z = spawn.getZ() + r.nextInt(2 * search + 1) - search;
        long start = now + WastelineConfig.DYNAMIC_GAS_WARNING.get() * 20L;
        GasRules.Zone zone = new GasRules.Zone(x, z, WastelineConfig.DYNAMIC_GAS_RADIUS.get(), start,
                start + WastelineConfig.DYNAMIC_GAS_DURATION.get() * 20L);
        GasZones.get(level).addDynamic(zone);
        WastelineMod.LOGGER.info("Dynamic gas zone at {}, {} (radius {})", x, z, zone.radius());
        return zone;
    }

    /** A green flare over a forming contaminated area, visible from far away. */
    static void flare(ServerLevel level, GasRules.Zone z) {
        if (!level.isLoaded(new BlockPos(z.x(), 64, z.z()))) {
            return;
        }
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, z.x(), z.z());
        ItemStack rocket = new ItemStack(Items.FIREWORK_ROCKET);
        rocket.set(DataComponents.FIREWORKS, new Fireworks(3, List.of(new FireworkExplosion(
                FireworkExplosion.Shape.LARGE_BALL, IntList.of(0x55FF55), IntList.of(0x228822), true, false))));
        level.addFreshEntity(new FireworkRocketEntity(level, z.x() + 0.5, y + 1, z.z() + 0.5, rocket));
    }

    // ------------------------------------------------------------ sync

    static void sync(ServerPlayer player, List<GasRules.Zone> zones) {
        PacketDistributor.sendToPlayer(player, new WastelinePayloads.GasZonesSync(zones));
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ServerLevel level = player.level().getServer().overworld();
            sync(player, GasZones.get(level).all(level.getGameTime()));
        }
    }
}
