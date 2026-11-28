package com.wasteline.climate;

import java.util.List;

import com.wasteline.config.WastelineConfig;
import com.wasteline.WastelineMod;
import com.wasteline.body.BodyState;
import com.wasteline.gear.ItemCondition;
import com.wasteline.gear.Wardrobe;
import com.wasteline.gear.Wetness;
import com.wasteline.registry.WastelineAttachments;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Measures each survivor's surroundings and applies body heat, wetness and clothing wear. */
@EventBusSubscriber(modid = WastelineMod.MOD_ID)
public final class ClimateEvents {
    private static ClimateParams params;

    private ClimateEvents() {
    }

    public static ClimateParams params() {
        if (params == null) {
            params = ClimateParams.fromConfig();
        }
        return params;
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Pre event) {
        params = ClimateParams.fromConfig();
    }

    /** Per-minute chance of catching a cold from being cold (used by the medical rules). */
    public static double coldChancePerMinute(ServerPlayer player) {
        return ClimateRules.coldChancePerMinute(player.getData(WastelineAttachments.CLIMATE), params());
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isAlive()
                || player.isCreative() || player.isSpectator()) {
            return;
        }
        ClimateParams p = params();
        ClimateState s = player.getData(WastelineAttachments.CLIMATE);
        BodyState body = player.getData(WastelineAttachments.BODY);

        // Continuous effects of the current feeling.
        ClimateRules.Feeling feeling = ClimateRules.feeling(s.heat(), p);
        float tick = 1f / 20f;
        if (feeling == ClimateRules.Feeling.COLD || feeling == ClimateRules.Feeling.FREEZING) {
            body.setEnergy(body.energy() - p.coldEnergyDrain() * tick);
        } else if (feeling == ClimateRules.Feeling.HOT) {
            body.setWater(body.water() - p.hotWaterDrain() * tick);
        }
        if (feeling == ClimateRules.Feeling.FREEZING) {
            float damage = s.accumulateFreeze(p.freezingDamage() * tick);
            if (damage > 0f) {
                player.hurtServer(player.level(), player.damageSources().freeze(), damage);
            }
        }

        if (player.tickCount % 40 == 0) {
            float held = isTorch(player.getMainHandItem()) || isTorch(player.getOffhandItem())
                    ? WastelineConfig.TORCH_WARMTH.get().floatValue() * 0.8f : 0f;
            s.setFireNearness(Math.max(held, fireNearness(player.level(), player.blockPosition(), p.fireRadius())));
        }
        if (player.tickCount % 20 != 0) {
            return;
        }
        ClimateRules.Environment env = measure(player, s.fireNearness());
        List<Wardrobe.Worn> worn = Wardrobe.worn(player);
        ClimateRules.tickSecond(s, env, Wardrobe.totalInsulation(worn), Wardrobe.rainThrough(player), p);
        for (Wardrobe.Worn w : worn) {
            float before = Wetness.get(w.stack());
            float after = ClimateRules.clothingWetness(before, w.clothing().waterproof(), env, p);
            if (Math.abs(after - before) >= 0.005f || (after == 0f && before > 0f)) {
                Wetness.set(w.stack(), after);
            }
        }
        player.syncData(WastelineAttachments.CLIMATE);
    }

    static ClimateRules.Environment measure(ServerPlayer player, float fireNearness) {
        ServerLevel level = player.level();
        BlockPos pos = player.blockPosition();
        BlockPos head = BlockPos.containing(player.getEyePosition());
        boolean sky = level.canSeeSky(head);
        var biome = level.getBiome(pos).value();
        boolean rain = level.isRaining() && sky && biome.hasPrecipitation();
        boolean water = player.isInWater() || level.getFluidState(pos).is(Fluids.WATER);
        return new ClimateRules.Environment(biome.getBaseTemperature(), pos.getY() - level.getSeaLevel(),
                level.isDarkOutside(), rain, !sky, fireNearness, water);
    }

    /** 0 to 1: how close the nearest heat source is (fire, lit campfire or furnace, lava). */
    public static float fireNearness(ServerLevel level, BlockPos center, int radius) {
        if (radius <= 0) {
            return 0f;
        }
        double best = 0.0;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    m.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                    float weight = heatWeight(level.getBlockState(m));
                    if (weight > 0f) {
                        double near = weight * Math.max(0.0, 1.0 - Math.sqrt(dx * dx + dy * dy + dz * dz) / (radius + 1.0));
                        best = Math.max(best, near);
                    }
                }
            }
        }
        return (float) best;
    }

    /** How strongly a block warms: 1 for fire, lava and lit campfires or furnaces; torches and lanterns a little. */
    private static float heatWeight(BlockState state) {
        if (state.is(BlockTags.FIRE) || state.is(Blocks.LAVA) || state.is(Blocks.MAGMA_BLOCK)) {
            return 1f;
        }
        boolean litBlock = state.is(BlockTags.CAMPFIRES) || state.is(Blocks.FURNACE)
                || state.is(Blocks.SMOKER) || state.is(Blocks.BLAST_FURNACE);
        if (litBlock && state.hasProperty(BlockStateProperties.LIT) && state.getValue(BlockStateProperties.LIT)) {
            return 1f;
        }
        boolean torch = state.is(Blocks.TORCH) || state.is(Blocks.WALL_TORCH) || state.is(Blocks.SOUL_TORCH)
                || state.is(Blocks.SOUL_WALL_TORCH) || state.is(Blocks.LANTERN) || state.is(Blocks.SOUL_LANTERN);
        return torch ? WastelineConfig.TORCH_WARMTH.get().floatValue() : 0f;
    }

    /** Torches and lanterns (placed or held) give a little warmth. */
    public static boolean isTorch(net.minecraft.world.item.ItemStack s) {
        return s.is(net.minecraft.world.item.Items.TORCH) || s.is(net.minecraft.world.item.Items.SOUL_TORCH)
                || s.is(net.minecraft.world.item.Items.LANTERN) || s.is(net.minecraft.world.item.Items.SOUL_LANTERN);
    }

    /** Hits wear down one worn piece of clothing. */
    @SubscribeEvent
    static void onDamaged(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isCreative()) {
            return;
        }
        List<Wardrobe.Worn> worn = Wardrobe.worn(player);
        if (worn.isEmpty() || event.getInflictedDamage() <= 0f) {
            return;
        }
        Wardrobe.Worn piece = worn.get(player.getRandom().nextInt(worn.size()));
        if (!piece.stack().isDamageableItem()) {
            int wear = Math.round(event.getInflictedDamage() * params().clothingWearPerDamage());
            ItemCondition.set(piece.stack(), ItemCondition.of(piece.stack()) - wear);
        }
    }
}
