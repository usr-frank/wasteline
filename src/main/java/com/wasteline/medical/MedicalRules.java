package com.wasteline.medical;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import org.jetbrains.annotations.Nullable;

import com.wasteline.WastelineMod;
import com.wasteline.body.BodyParams;
import com.wasteline.body.BodyState;
import com.wasteline.registry.WastelineDataMaps.MedicalUse;

import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;

/**
 * Wounds, fractures, diseases and medicine as pure rules on {@link MedicalState}
 * (and {@link BodyState} where blood, shock or stamina change). No events, no
 * player: {@link MedicalEvents} applies the outcomes; GameTests drive these directly.
 */
public final class MedicalRules {
    public static final Identifier WOUND_INFECTION = WastelineMod.id("wound_infection");
    public static final Identifier COLD = WastelineMod.id("cold");
    public static final Identifier VITAMINS = WastelineMod.id("vitamins");

    /** What one tick of the medical rules asks the event layer to do to the player. */
    public record Outcome(float bloodLoss, float energyDrain, float waterDrain, float healthDamage,
                          boolean vomit, List<Disease.Symptom> symptoms, List<Identifier> caught) {
    }

    private MedicalRules() {
    }

    /** Per-second chance equivalent to a per-minute chance. */
    public static double perSecond(double perMinute) {
        return perMinute <= 0 ? 0 : perMinute >= 1 ? 1 : 1 - Math.pow(1 - perMinute, 1.0 / 60.0);
    }

    public static void ensureBloodType(MedicalState m, MedicalParams p, RandomSource random) {
        if (m.bloodType().isEmpty()) {
            m.setBloodType(BloodType.random(random, p.bloodTypeWeights()));
        }
    }

    /** Chance multiplier for catching anything (global setting and multivitamins). */
    public static float catchMultiplier(MedicalState m, MedicalParams p) {
        return p.diseaseCatchMultiplier() * (m.onMedication(VITAMINS) ? p.vitaminCatchMultiplier() : 1f);
    }

    /** Rolls exposure to a disease. Returns true if it was newly caught. */
    public static boolean expose(MedicalState m, MedicalParams p, Identifier disease, double chance, RandomSource random) {
        return random.nextDouble() < chance * catchMultiplier(m, p) && m.catchDisease(disease);
    }

    /** A wounding hit may open a bleeding wound. Returns true if it did. */
    public static boolean rollWound(MedicalState m, MedicalParams p, float damage, RandomSource random) {
        if (damage <= 0f || m.wounds().size() >= p.maxWounds()) {
            return false;
        }
        double chance = Math.min(0.95, p.woundChanceBase() + p.woundChancePerDamage() * damage);
        if (random.nextDouble() < chance) {
            m.addWound();
            return true;
        }
        return false;
    }

    /** A long fall may break a leg. Returns true if it did. */
    public static boolean rollFracture(MedicalState m, MedicalParams p, float fallDistance, RandomSource random) {
        if (fallDistance < p.fractureMinFall() || m.fracture() == MedicalState.Fracture.BROKEN) {
            return false;
        }
        double chance = Math.min(1.0, (fallDistance - p.fractureMinFall() + 1f) * p.fractureChancePerBlock());
        if (random.nextDouble() < chance) {
            m.setFracture(MedicalState.Fracture.BROKEN, 0);
            return true;
        }
        return false;
    }

    public static float bleedPerSecond(MedicalState m, MedicalParams p) {
        return m.bleedingWounds() * p.bleedRate();
    }

    /**
     * One server tick. Per-second rolls (infection, colds, vomiting, symptoms) happen when
     * {@code secondBoundary} is true.
     *
     * @param diseases lookup of disease definitions by id (null for unknown)
     * @param coldChancePerMinute chance of catching a cold this minute from being cold (from the climate rules)
     */
    public static Outcome tick(MedicalState m, MedicalParams p, Function<Identifier, @Nullable Disease> diseases,
                               RandomSource random, boolean secondBoundary, double coldChancePerMinute) {
        List<Identifier> caught = new ArrayList<>();
        List<Disease.Symptom> symptoms = new ArrayList<>();
        float tick = 1f / 20f;

        // Wounds: dressed wounds close with time; open or dirty ones risk infection.
        List<MedicalState.Wound> wounds = new ArrayList<>();
        for (MedicalState.Wound w : m.wounds()) {
            MedicalState.Wound aged = new MedicalState.Wound(w.ageTicks() + 1, w.dressing(), w.disinfected());
            if (!(w.dressing() != MedicalState.Dressing.NONE && aged.ageTicks() >= p.bandagedHealTicks())) {
                wounds.add(aged);
            }
            if (secondBoundary && !w.disinfected()) {
                double perMinute = switch (w.dressing()) {
                    case NONE -> p.infectionChanceOpen();
                    case RAG -> p.infectionChanceRag();
                    case BANDAGE -> p.infectionChanceBandage();
                };
                if (expose(m, p, WOUND_INFECTION, perSecond(perMinute), random)) {
                    caught.add(WOUND_INFECTION);
                }
            }
        }
        if (wounds.size() != m.wounds().size()) {
            m.setWounds(wounds);
        } else {
            m.setWoundsQuietly(wounds);
        }

        if (secondBoundary && coldChancePerMinute > 0 && expose(m, p, COLD, perSecond(coldChancePerMinute), random)) {
            caught.add(COLD);
        }

        // Fracture healing (only once splinted).
        if (m.fracture() == MedicalState.Fracture.SPLINTED) {
            m.tickFracture();
            if (m.fractureTicks() >= p.splintedHealTicks()) {
                m.setFracture(MedicalState.Fracture.NONE, 0);
            }
        }

        // Diseases: progress, recover, apply symptoms.
        float energy = 0f, water = 0f, health = 0f;
        boolean vomit = false;
        List<MedicalState.ActiveDisease> next = new ArrayList<>();
        boolean changed = false;
        for (MedicalState.ActiveDisease d : m.diseases()) {
            Disease def = diseases.apply(d.id());
            if (def == null) {
                next.add(d);
                continue;
            }
            boolean treated = def.curedBy().stream().anyMatch(m::onMedication);
            int recovery = treated ? d.recoveryTicks() + 1 : d.recoveryTicks();
            if (recovery >= def.recoverySeconds() * 20) {
                changed = true;
                continue; // cured
            }
            Disease.Stage stage = def.stage(d.stage());
            energy += stage.energyDrain() * tick;
            water += stage.waterDrain() * tick;
            health += stage.healthDrain() * tick;
            if (secondBoundary) {
                symptoms.addAll(stage.effects());
                if (random.nextDouble() < perSecond(stage.vomitChancePerMinute())) {
                    vomit = true;
                }
            }
            int stageTicks = d.stageTicks() + 1;
            if (stageTicks < stage.durationSeconds() * 20) {
                next.add(new MedicalState.ActiveDisease(d.id(), d.stage(), stageTicks, recovery));
            } else if (d.stage() + 1 < def.stages().size()) {
                next.add(new MedicalState.ActiveDisease(d.id(), d.stage() + 1, 0, recovery));
                changed = true;
            } else if (def.progressesTo().isPresent()) {
                Identifier worse = def.progressesTo().get();
                if (next.stream().noneMatch(x -> x.id().equals(worse))) {
                    next.add(new MedicalState.ActiveDisease(worse, 0, 0, 0));
                    caught.add(worse);
                }
                changed = true;
            } else if (def.recoversNaturally()) {
                changed = true; // wore off
            } else {
                next.add(new MedicalState.ActiveDisease(d.id(), d.stage(), stageTicks, recovery));
            }
        }
        if (changed) {
            m.setDiseases(next);
        } else {
            m.setDiseasesQuietly(next);
        }

        m.tickMedications();
        m.tickPainkiller();
        return new Outcome(bleedPerSecond(m, p) * tick, energy, water, health, vomit, symptoms, caught);
    }

    // ------------------------------------------------------------- medicine

    public enum UseResult { APPLIED, NOTHING_TO_TREAT, NEEDS_IV_KIT, HEMOLYTIC_REACTION }

    /**
     * Applies a medical item to a survivor. Blood bag items pass the bag's blood type as
     * {@code bagType}. Returns what happened; NOTHING_TO_TREAT means the item should not be used up.
     */
    public static UseResult applyUse(MedicalUse use, MedicalState m, BodyState body, BodyParams bp, MedicalParams p,
                                     boolean hasIvKit, @Nullable BloodType bagType) {
        if (use.requiresIvKit() && !hasIvKit) {
            return UseResult.NEEDS_IV_KIT;
        }
        boolean did = false;
        UseResult result = UseResult.APPLIED;

        if (use.dressing().isPresent()) {
            did |= dressWound(m, use.dressing().get());
        }
        if (use.disinfect() && !m.wounds().isEmpty()) {
            List<MedicalState.Wound> cleaned = new ArrayList<>();
            for (MedicalState.Wound w : m.wounds()) {
                cleaned.add(new MedicalState.Wound(w.ageTicks(), w.dressing(), true));
            }
            m.setWounds(cleaned);
            did = true;
        }
        if (use.splint() && m.fracture() == MedicalState.Fracture.BROKEN) {
            m.setFracture(MedicalState.Fracture.SPLINTED, 0);
            did = true;
        }
        if (use.medication().isPresent() && use.medicationSeconds() > 0) {
            m.setMedication(use.medication().get(), use.medicationSeconds() * 20);
            did = true;
        }
        if (use.painkillerSeconds() > 0) {
            m.setPainkillerTicks(use.painkillerSeconds() * 20);
            did = true;
        }
        if (use.transfuse() && bagType != null) {
            BloodType recipient = m.bloodType().orElse(BloodType.O_POS);
            if (recipient.canReceiveFrom(bagType)) {
                body.setBlood(Math.min(bp.maxBlood(), body.blood() + p.bloodBagAmount()));
            } else {
                body.setBlood(body.blood() - p.hemolyticBloodLoss());
                body.setShock(Math.min(100f, body.shock() + p.hemolyticShock()));
                result = UseResult.HEMOLYTIC_REACTION;
            }
            did = true;
        }
        if (use.shock() != 0f) {
            body.setShock(Math.clamp(body.shock() + use.shock(), 0f, 100f));
            did = true;
        }
        if (use.stamina() != 0f) {
            body.setStamina(Math.min(body.maxStamina(), body.stamina() + use.stamina()));
            did = true;
        }
        if (use.blood() != 0f) {
            body.setBlood(Math.min(bp.maxBlood(), body.blood() + use.blood()));
            did = true;
        }
        if (use.water() != 0f) {
            body.setWater(Math.min(bp.maxWater(), body.water() + use.water()));
            did = true;
        }
        if (use.wake() && body.isUnconscious()) {
            body.setUnconsciousTicks(0);
            did = true;
        }
        if (use.bloodTest()) {
            m.setBloodTypeKnown(true);
            did = true;
        }
        return did ? result : UseResult.NOTHING_TO_TREAT;
    }

    /** Dresses the first bleeding wound. Returns false if nothing is bleeding. */
    public static boolean dressWound(MedicalState m, MedicalState.Dressing dressing) {
        List<MedicalState.Wound> list = new ArrayList<>(m.wounds());
        for (int i = 0; i < list.size(); i++) {
            MedicalState.Wound w = list.get(i);
            if (w.bleeding()) {
                list.set(i, new MedicalState.Wound(0, dressing, w.disinfected()));
                m.setWounds(list);
                return true;
            }
        }
        return false;
    }

    /** Draws a bag of blood from a donor. */
    public static void drawBlood(BodyState donor, MedicalParams p) {
        donor.setBlood(donor.blood() - p.bloodBagAmount());
    }
}
