package com.wasteline.medical;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.wasteline.WastelineMod;
import com.wasteline.body.BodyEvents;
import com.wasteline.body.BodyRules;
import com.wasteline.body.BodyState;
import com.wasteline.body.FoodRules;
import com.wasteline.registry.WastelineAttachments;
import com.wasteline.registry.WastelineDataMaps;
import com.wasteline.registry.WastelineDataMaps.MedicalUse;
import com.wasteline.registry.WastelineItems;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Wires the medical rules into the game. All decisions are made on the server. */
@EventBusSubscriber(modid = WastelineMod.MOD_ID)
public final class MedicalEvents {
    /** Damage types that can open bleeding wounds (mob and player attacks, arrows, explosions...). */
    public static final TagKey<DamageType> CAUSES_WOUNDS =
            TagKey.create(Registries.DAMAGE_TYPE, WastelineMod.id("causes_wounds"));
    public static final ResourceKey<DamageType> SICKNESS =
            ResourceKey.create(Registries.DAMAGE_TYPE, WastelineMod.id("sickness"));

    private static final Identifier FRACTURE_MODIFIER = WastelineMod.id("fracture");
    private static final int SYNC_REFRESH_TICKS = 20;
    private static final int SYMPTOM_EFFECT_TICKS = 50;

    private static MedicalParams params;

    private MedicalEvents() {
    }

    public static MedicalParams params() {
        if (params == null) {
            params = MedicalParams.fromConfig();
        }
        return params;
    }

    /** Disease definitions as loaded from datapacks. */
    public static @Nullable Disease disease(MinecraftServer server, Identifier id) {
        Registry<Disease> registry = server.registryAccess().lookupOrThrow(Disease.REGISTRY_KEY);
        return registry.getValue(id);
    }

    private static boolean survivor(Player p) {
        return p.isAlive() && !p.isCreative() && !p.isSpectator();
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Pre event) {
        params = MedicalParams.fromConfig();
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        Player p = event.getEntity();
        if (!(p instanceof ServerPlayer player)) {
            // Client side: a broken leg (without painkillers) means no sprinting.
            MedicalState m = p.getData(WastelineAttachments.MEDICAL);
            if (m.fracture() != MedicalState.Fracture.NONE && !m.onPainkillers()) {
                p.setSprinting(false);
            }
            return;
        }
        if (!survivor(player)) {
            return;
        }
        MedicalParams mp = params();
        MedicalState m = player.getData(WastelineAttachments.MEDICAL);
        BodyState body = player.getData(WastelineAttachments.BODY);
        MedicalRules.ensureBloodType(m, mp, player.getRandom());

        boolean second = player.tickCount % 20 == 0;
        MinecraftServer server = player.level().getServer();
        MedicalRules.Outcome o = MedicalRules.tick(m, mp, id -> disease(server, id), player.getRandom(),
                second, com.wasteline.climate.ClimateEvents.coldChancePerMinute(player));
        applyOutcome(player, body, o);

        if (second) {
            spreadContagion(player, m, mp);
        }
        if (second) {
            announceNewDiseases(player, m);
        }
        if (player.tickCount % 10 == 0) {
            applyFracture(player, m, mp);
        }
        if (m.takeSyncDue(SYNC_REFRESH_TICKS)) {
            player.syncData(WastelineAttachments.MEDICAL);
        }
    }

    private static void applyOutcome(ServerPlayer player, BodyState body, MedicalRules.Outcome o) {
        body.setBlood(body.blood() - o.bloodLoss());
        body.setEnergy(body.energy() - o.energyDrain());
        body.setWater(body.water() - o.waterDrain());
        float damage = player.getData(WastelineAttachments.MEDICAL).accumulateSickness(o.healthDamage());
        if (damage > 0f) {
            player.hurtServer(player.level(), player.damageSources().source(SICKNESS), damage);
        }
        for (Disease.Symptom s : o.symptoms()) {
            player.addEffect(new MobEffectInstance(s.effect(), SYMPTOM_EFFECT_TICKS, s.amplifier(), false, false, true));
        }
        if (o.vomit()) {
            BodyRulesBridge.vomit(player, body);
        }
    }

    /** Contagious diseases jump to survivors standing close by. */
    private static void spreadContagion(ServerPlayer carrier, MedicalState m, MedicalParams mp) {
        if (m.diseases().isEmpty()) {
            return;
        }
        MinecraftServer server = carrier.level().getServer();
        for (MedicalState.ActiveDisease d : m.diseases()) {
            Disease def = disease(server, d.id());
            if (def == null || def.contagion().isEmpty()) {
                continue;
            }
            Disease.Contagion c = def.contagion().get();
            double perSecond = MedicalRules.perSecond(c.chancePerMinute());
            for (ServerPlayer other : carrier.level().players()) {
                if (other != carrier && survivor(other) && other.distanceTo(carrier) <= c.radius()) {
                    MedicalRules.expose(other.getData(WastelineAttachments.MEDICAL), mp, d.id(), perSecond, other.getRandom());
                }
            }
        }
    }

    /** A broken leg slows you down (less once splinted); painkillers mask it. */
    private static void applyFracture(ServerPlayer player, MedicalState m, MedicalParams mp) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) {
            return;
        }
        float penalty = m.onPainkillers() ? 0f : switch (m.fracture()) {
            case NONE -> 0f;
            case BROKEN -> mp.fractureSpeedPenalty();
            case SPLINTED -> mp.splintedSpeedPenalty();
        };
        if (penalty <= 0f) {
            speed.removeModifier(FRACTURE_MODIFIER);
        } else {
            speed.addOrUpdateTransientModifier(new AttributeModifier(FRACTURE_MODIFIER, -penalty,
                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            if (player.isSprinting()) {
                player.setSprinting(false);
            }
        }
    }

    @SubscribeEvent
    static void onDamaged(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && survivor(player)
                && event.getSource().is(CAUSES_WOUNDS)) {
            MedicalRules.rollWound(player.getData(WastelineAttachments.MEDICAL), params(),
                    event.getInflictedDamage(), player.getRandom());
        }
    }

    @SubscribeEvent
    static void onFall(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && survivor(player)
                && MedicalRules.rollFracture(player.getData(WastelineAttachments.MEDICAL), params(),
                (float) event.getDistance(), player.getRandom())) {
            player.sendSystemMessage(Component.translatable("message.wasteline.fracture"));
        }
    }

    // ------------------------------------------------------------ eating, drinking and medicine

    @SubscribeEvent
    static void onConsumed(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !survivor(player)) {
            return;
        }
        ItemStack used = event.getItem();
        MedicalState m = player.getData(WastelineAttachments.MEDICAL);

        List<WastelineDataMaps.Exposure> exposures = used.typeHolder().getData(WastelineDataMaps.DISEASE_EXPOSURE);
        boolean safeWater = used.getOrDefault(WastelineItems.WATER_SAFE.get(), false);
        if (com.wasteline.food.FoodDecay.isRotten(used)) {
            MedicalRules.expose(m, params(), WastelineMod.id("food_poisoning"),
                    com.wasteline.config.WastelineConfig.ROTTEN_POISON_CHANCE.get(), player.getRandom());
        }
        if (exposures != null && !safeWater) {
            for (WastelineDataMaps.Exposure e : exposures) {
                MedicalRules.expose(m, params(), e.disease(), e.chance(), player.getRandom());
            }
        }

        MedicalUse use = used.typeHolder().getData(WastelineDataMaps.MEDICAL_USE);
        if (use == null) {
            return;
        }
        boolean applied = treat(player, player, used, use);
        if (!applied) {
            // Nothing to treat: give the item back instead of wasting it.
            ItemStack back = event.getResultStack();
            if (back.isEmpty()) {
                event.setResultStack(used.copyWithCount(1));
            } else if (ItemStack.isSameItemSameComponents(back, used)) {
                back.grow(1);
            } else if (!player.getInventory().add(used.copyWithCount(1))) {
                player.drop(used.copyWithCount(1), false);
            }
        }
    }

    /** Diseases each survivor knew about at the last check, to name a new one when it starts. */
    private static final java.util.Map<java.util.UUID, java.util.Set<net.minecraft.resources.Identifier>> KNOWN =
            new java.util.concurrent.ConcurrentHashMap<>();

    @SubscribeEvent
    static void onLogout(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
        KNOWN.remove(event.getEntity().getUUID());
    }

    /** "You feel sick: Food poisoning" the first second a disease is active, whatever caused it. */
    static void announceNewDiseases(ServerPlayer player, MedicalState m) {
        java.util.Set<net.minecraft.resources.Identifier> now = new java.util.HashSet<>();
        m.diseases().forEach(d -> now.add(d.id()));
        java.util.Set<net.minecraft.resources.Identifier> before = KNOWN.put(player.getUUID(), now);
        if (before == null) {
            return; // first check after login: don't announce old diseases
        }
        for (net.minecraft.resources.Identifier id : now) {
            if (!before.contains(id)) {
                player.sendSystemMessage(Component.translatable("message.wasteline.caught_disease",
                        Component.translatable("disease." + id.getNamespace() + "." + id.getPath()))
                        .withStyle(net.minecraft.ChatFormatting.RED));
            }
        }
    }

    /** Using a medical item on another survivor treats them instead of you. */
    @SubscribeEvent
    static void onUseOnPlayer(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof Player target)) {
            return;
        }
        ItemStack stack = event.getItemStack();
        MedicalUse use = stack.typeHolder().getData(WastelineDataMaps.MEDICAL_USE);
        if (use == null) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getEntity() instanceof ServerPlayer medic && target instanceof ServerPlayer patient && survivor(patient)) {
            if (treat(medic, patient, stack, use) && !medic.isCreative()) {
                stack.shrink(1);
            }
        }
    }

    /**
     * Applies one medical item from {@code medic} to {@code patient}. Returns true if the item was used up.
     * Messages go to the medic.
     */
    static boolean treat(ServerPlayer medic, ServerPlayer patient, ItemStack item, MedicalUse use) {
        MedicalParams mp = params();
        MedicalState m = patient.getData(WastelineAttachments.MEDICAL);
        BodyState body = patient.getData(WastelineAttachments.BODY);
        MedicalRules.ensureBloodType(m, mp, patient.getRandom());

        if (use.drawBlood()) {
            MedicalRules.drawBlood(body, mp);
            ItemStack bag = new ItemStack(WastelineItems.BLOOD_BAG.get());
            bag.set(WastelineItems.BLOOD_TYPE.get(), m.bloodType().orElse(BloodType.O_POS));
            if (!medic.getInventory().add(bag)) {
                medic.drop(bag, false);
            }
            patient.syncData(WastelineAttachments.BODY);
            return true;
        }

        boolean hasIvKit = hasItem(medic.getInventory(), WastelineItems.IV_KIT.get().getDefaultInstance());
        BloodType bagType = use.transfuse() ? item.getOrDefault(WastelineItems.BLOOD_TYPE.get(), BloodType.O_POS) : null;
        boolean wasOut = body.isUnconscious();
        MedicalRules.UseResult result = MedicalRules.applyUse(use, m, body, BodyEvents.params(), mp, hasIvKit, bagType);
        switch (result) {
            case NOTHING_TO_TREAT -> {
                medic.sendSystemMessage(Component.translatable(use.dressing().isPresent()
                        ? "message.wasteline.not_bleeding" : "message.wasteline.nothing_to_treat"), true);
                return false;
            }
            case NEEDS_IV_KIT -> {
                medic.sendSystemMessage(Component.translatable("message.wasteline.needs_iv_kit"));
                return false;
            }
            default -> {
            }
        }
        if (use.requiresIvKit() && !medic.isCreative()) {
            removeOne(medic.getInventory(), WastelineItems.IV_KIT.get().getDefaultInstance());
        }
        if (wasOut && !body.isUnconscious()) {
            BodyRules.setKnockedOutModifiers(patient, false);
        }
        if (use.bloodTest()) {
            medic.sendSystemMessage(Component.translatable("message.wasteline.blood_type",
                    patient.getDisplayName(), m.bloodType().orElse(BloodType.O_POS).label()));
        }
        m.markDirty();
        patient.syncData(WastelineAttachments.BODY);
        return true;
    }

    private static boolean hasItem(Inventory inv, ItemStack like) {
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (ItemStack.isSameItem(inv.getItem(i), like)) {
                return true;
            }
        }
        return false;
    }

    private static void removeOne(Inventory inv, ItemStack like) {
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (ItemStack.isSameItem(inv.getItem(i), like)) {
                inv.getItem(i).shrink(1);
                return;
            }
        }
    }

    /** Vomiting from sickness reuses the overeating rules. */
    private static final class BodyRulesBridge {
        static void vomit(ServerPlayer player, BodyState body) {
            body.setEnergy(body.energy() - BodyEvents.params().vomitEnergyLoss());
            body.setWater(body.water() - BodyEvents.params().vomitWaterLoss());
            body.setStomach(0f);
            FoodRules.vomitEffects(player);
        }
    }

}
