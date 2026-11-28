package com.wasteline.gametest;

import java.util.List;

import com.wasteline.WastelineMod;
import com.wasteline.body.BodyEvents;
import com.wasteline.body.BodyParams;
import com.wasteline.body.BodyRules;
import com.wasteline.body.BodyState;
import com.wasteline.medical.BloodType;
import com.wasteline.medical.Disease;
import com.wasteline.medical.MedicalEvents;
import com.wasteline.medical.MedicalParams;
import com.wasteline.medical.MedicalRules;
import com.wasteline.medical.MedicalState;
import com.wasteline.registry.WastelineDataMaps;
import com.wasteline.registry.WastelineDataMaps.MedicalUse;
import com.wasteline.registry.WastelineItems;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Phase 2 GameTests: one per disease (caught through its real trigger, then cured
 * by the medicine its JSON names) and one per medicine. Disease definitions and
 * item effects are read from the loaded datapack, so broken JSON fails a test.
 */
final class MedicalGameTests {
    private MedicalGameTests() {
    }

    static void registerAll() {
        for (String d : List.of("cholera", "salmonella", "food_poisoning", "cold", "flu", "pneumonia", "wound_infection", "gas_poisoning")) {
            WastelineGameTests.test("disease_" + d + "_is_curable", h -> diseaseIsCurable(h, WastelineMod.id(d)));
        }
        WastelineGameTests.test("disease_triggers_catch", MedicalGameTests::diseaseTriggersCatch);
        WastelineGameTests.test("cold_becomes_flu_becomes_pneumonia", MedicalGameTests::coldProgresses);
        WastelineGameTests.test("food_poisoning_wears_off", MedicalGameTests::foodPoisoningWearsOff);
        WastelineGameTests.test("wounds_from_hits", MedicalGameTests::woundsFromHits);
        WastelineGameTests.test("medicine_bandage_stops_bleeding", MedicalGameTests::bandageStopsBleeding);
        WastelineGameTests.test("medicine_rag_is_dirtier_than_bandage", MedicalGameTests::ragIsDirty);
        WastelineGameTests.test("medicine_disinfectant_prevents_infection", MedicalGameTests::disinfectantPrevents);
        WastelineGameTests.test("medicine_splint_heals_fracture", MedicalGameTests::splintHealsFracture);
        WastelineGameTests.test("medicine_morphine_kills_pain", MedicalGameTests::morphine);
        WastelineGameTests.test("medicine_epinephrine_wakes", MedicalGameTests::epinephrine);
        WastelineGameTests.test("medicine_tetracycline", h -> medication(h, WastelineItems.TETRACYCLINE.get(), "antibiotic"));
        WastelineGameTests.test("medicine_charcoal", h -> medication(h, WastelineItems.CHARCOAL.get(), "charcoal"));
        WastelineGameTests.test("medicine_multivitamins_resist_disease", MedicalGameTests::vitamins);
        WastelineGameTests.test("medicine_saline_needs_iv_kit", MedicalGameTests::saline);
        WastelineGameTests.test("medicine_blood_test_reveals_type", MedicalGameTests::bloodTest);
        WastelineGameTests.test("blood_bag_draw_and_transfuse", MedicalGameTests::bloodBag);
        WastelineGameTests.test("wrong_blood_type_hemolytic_reaction", MedicalGameTests::hemolytic);
        WastelineGameTests.test("blood_type_compatibility", MedicalGameTests::compatibility);
        WastelineGameTests.test("medical_state_survives_save", MedicalGameTests::survivesSave);
    }

    // ------------------------------------------------------------- helpers

    private static final RandomSource RANDOM = RandomSource.create(42);

    private static MedicalParams mp() {
        return MedicalEvents.params();
    }

    /** Config params with every "chance" forced to certainty, for deterministic triggers. */
    private static MedicalParams certain() {
        MedicalParams p = mp();
        return new MedicalParams(1f, 1f, p.maxWounds(), p.bleedRate(), p.bandagedHealTicks(),
                1f, 1f, 1f, p.fractureMinFall(), 1f, p.splintedHealTicks(),
                p.fractureSpeedPenalty(), p.splintedSpeedPenalty(), 1f, p.vitaminCatchMultiplier(),
                p.bloodBagAmount(), p.hemolyticBloodLoss(), p.hemolyticShock(), p.bloodTypeWeights());
    }

    private static BodyState body() {
        BodyState s = new BodyState();
        BodyRules.initFresh(s, BodyEvents.params());
        return s;
    }

    private static MedicalUse use(Item item) {
        MedicalUse u = new ItemStack(item).typeHolder().getData(WastelineDataMaps.MEDICAL_USE);
        if (u == null) {
            throw new IllegalStateException("no wasteline:medical_use entry for " + item);
        }
        return u;
    }

    private static Disease def(GameTestHelper h, Identifier id) {
        Disease d = MedicalEvents.disease(h.getLevel().getServer(), id);
        h.assertTrue(d != null, "disease " + id + " must load from data/wasteline/wasteline/disease/");
        return d;
    }

    private static void ticks(GameTestHelper h, MedicalState m, MedicalParams p, int count, double coldChance) {
        for (int i = 0; i < count; i++) {
            MedicalRules.tick(m, p, id -> MedicalEvents.disease(h.getLevel().getServer(), id), RANDOM, i % 20 == 0, coldChance);
        }
    }

    private static MedicalRules.UseResult apply(Item item, MedicalState m, BodyState b, boolean ivKit, BloodType bag) {
        return MedicalRules.applyUse(use(item), m, b, BodyEvents.params(), mp(), ivKit, bag);
    }

    // --------------------------------------------------------------- diseases

    private static void diseaseIsCurable(GameTestHelper h, Identifier id) {
        Disease d = def(h, id);
        h.assertFalse(d.curedBy().isEmpty(), id + " must name a cure");
        MedicalState m = new MedicalState();
        m.catchDisease(id);
        m.setMedication(d.curedBy().get(0), (d.recoverySeconds() + 5) * 20);
        ticks(h, m, mp(), d.recoverySeconds() * 20 + 2, 0.0);
        h.assertFalse(m.has(id), id + " must be cured by " + d.curedBy().get(0) + " within " + d.recoverySeconds() + " s");
        h.succeed();
    }

    private static void diseaseTriggersCatch(GameTestHelper h) {
        // Food and water triggers are data-driven; each disease that comes from food must have one.
        for (var pair : List.of(
                new Object[] {Items.POTION, "cholera"},
                new Object[] {Items.CHICKEN, "salmonella"},
                new Object[] {Items.ROTTEN_FLESH, "food_poisoning"})) {
            List<WastelineDataMaps.Exposure> ex = new ItemStack((Item) pair[0]).typeHolder()
                    .getData(WastelineDataMaps.DISEASE_EXPOSURE);
            Identifier id = WastelineMod.id((String) pair[1]);
            h.assertTrue(ex != null && ex.stream().anyMatch(e -> e.disease().equals(id) && e.chance() > 0),
                    pair[0] + " must be able to give " + id);
            MedicalState m = new MedicalState();
            h.assertTrue(MedicalRules.expose(m, certain(), id, 1.0, RANDOM) && m.has(id), "exposure catches " + id);
        }
        // Being cold (climate rules) gives colds; open wounds get infected.
        MedicalState wet = new MedicalState();
        ticks(h, wet, certain(), 21, 1.0);
        h.assertTrue(wet.has(MedicalRules.COLD), "being cold must be able to give a cold");
        MedicalState hurt = new MedicalState();
        hurt.addWound();
        ticks(h, hurt, certain(), 21, 0.0);
        h.assertTrue(hurt.has(MedicalRules.WOUND_INFECTION), "an open wound must be able to get infected");
        h.succeed();
    }

    private static void coldProgresses(GameTestHelper h) {
        MedicalState m = new MedicalState();
        m.catchDisease(MedicalRules.COLD);
        Disease cold = def(h, MedicalRules.COLD);
        int coldTicks = cold.stages().stream().mapToInt(s -> s.durationSeconds() * 20).sum();
        ticks(h, m, mp(), coldTicks + 1, 0.0);
        h.assertTrue(m.has(WastelineMod.id("flu")) && !m.has(MedicalRules.COLD), "an untreated cold becomes flu");
        Disease flu = def(h, WastelineMod.id("flu"));
        int fluTicks = flu.stages().stream().mapToInt(s -> s.durationSeconds() * 20).sum();
        ticks(h, m, mp(), fluTicks + 1, 0.0);
        h.assertTrue(m.has(WastelineMod.id("pneumonia")), "untreated flu becomes pneumonia");
        h.succeed();
    }

    private static void foodPoisoningWearsOff(GameTestHelper h) {
        Identifier id = WastelineMod.id("food_poisoning");
        Disease d = def(h, id);
        MedicalState m = new MedicalState();
        m.catchDisease(id);
        int total = d.stages().stream().mapToInt(s -> s.durationSeconds() * 20).sum();
        ticks(h, m, mp(), total + 1, 0.0);
        h.assertFalse(m.has(id), "food poisoning wears off on its own");
        h.succeed();
    }

    private static void woundsFromHits(GameTestHelper h) {
        MedicalState m = new MedicalState();
        boolean opened = false;
        for (int i = 0; i < 20 && !opened; i++) {
            opened = MedicalRules.rollWound(m, certain(), 3f, RANDOM); // capped at 95% per hit
        }
        h.assertTrue(opened, "a wounding hit opens a wound");
        h.assertTrue(MedicalRules.bleedPerSecond(m, mp()) == mp().bleedRate(), "one open wound bleeds at bleedRate");
        for (int i = 0; i < 100; i++) {
            MedicalRules.rollWound(m, certain(), 3f, RANDOM);
        }
        h.assertTrue(m.wounds().size() == mp().maxWounds(), "wounds are capped at maxWounds");
        h.succeed();
    }

    // --------------------------------------------------------------- medicines

    private static void bandageStopsBleeding(GameTestHelper h) {
        MedicalState m = new MedicalState();
        m.addWound();
        BodyState b = body();
        h.assertTrue(apply(WastelineItems.BANDAGE.get(), m, b, false, null) == MedicalRules.UseResult.APPLIED, "bandage applies");
        h.assertTrue(m.bleedingWounds() == 0, "a bandaged wound stops bleeding");
        ticks(h, m, mp(), mp().bandagedHealTicks() + 1, 0.0);
        h.assertTrue(m.wounds().isEmpty(), "a bandaged wound closes with time");
        h.assertTrue(apply(WastelineItems.BANDAGE.get(), m, b, false, null) == MedicalRules.UseResult.NOTHING_TO_TREAT,
                "no wound, nothing to bandage");
        h.succeed();
    }

    private static void ragIsDirty(GameTestHelper h) {
        MedicalState m = new MedicalState();
        m.addWound();
        apply(WastelineItems.RAG.get(), m, body(), false, null);
        h.assertTrue(m.wounds().get(0).dressing() == MedicalState.Dressing.RAG && m.bleedingWounds() == 0, "rag stops bleeding");
        h.assertTrue(mp().infectionChanceRag() > mp().infectionChanceBandage(), "a rag is a dirtier dressing than a bandage");
        h.succeed();
    }

    private static void disinfectantPrevents(GameTestHelper h) {
        MedicalState m = new MedicalState();
        m.addWound();
        apply(WastelineItems.DISINFECTANT_SPRAY.get(), m, body(), false, null);
        h.assertTrue(m.wounds().get(0).disinfected(), "disinfectant cleans the wound");
        ticks(h, m, certain(), 20 * 30, 0.0);
        h.assertFalse(m.has(MedicalRules.WOUND_INFECTION), "a disinfected wound never gets infected");
        h.succeed();
    }

    private static void splintHealsFracture(GameTestHelper h) {
        MedicalState m = new MedicalState();
        h.assertFalse(MedicalRules.rollFracture(m, certain(), mp().fractureMinFall() - 1f, RANDOM), "short falls never break legs");
        h.assertTrue(MedicalRules.rollFracture(m, certain(), mp().fractureMinFall() + 2f, RANDOM), "long falls break legs");
        ticks(h, m, mp(), 200, 0.0);
        h.assertTrue(m.fracture() == MedicalState.Fracture.BROKEN, "an unsplinted fracture does not heal");
        apply(WastelineItems.SPLINT.get(), m, body(), false, null);
        h.assertTrue(m.fracture() == MedicalState.Fracture.SPLINTED, "splint applies");
        ticks(h, m, mp(), mp().splintedHealTicks() + 1, 0.0);
        h.assertTrue(m.fracture() == MedicalState.Fracture.NONE, "a splinted fracture heals");
        h.succeed();
    }

    private static void morphine(GameTestHelper h) {
        MedicalState m = new MedicalState();
        BodyState b = body();
        b.setShock(80f);
        apply(WastelineItems.MORPHINE.get(), m, b, false, null);
        h.assertTrue(m.onPainkillers() && b.shock() == 0f, "morphine masks pain and clears shock");
        h.succeed();
    }

    private static void epinephrine(GameTestHelper h) {
        MedicalState m = new MedicalState();
        BodyState b = body();
        b.setUnconsciousTicks(400);
        b.setStamina(0f);
        apply(WastelineItems.EPINEPHRINE.get(), m, b, false, null);
        h.assertFalse(b.isUnconscious(), "epinephrine wakes an unconscious survivor");
        h.assertTrue(b.stamina() > 0f, "epinephrine restores stamina");
        h.succeed();
    }

    private static void medication(GameTestHelper h, Item item, String medication) {
        MedicalState m = new MedicalState();
        apply(item, m, body(), false, null);
        h.assertTrue(m.onMedication(WastelineMod.id(medication)), item + " starts " + medication);
        h.succeed();
    }

    private static void vitamins(GameTestHelper h) {
        MedicalState m = new MedicalState();
        float before = MedicalRules.catchMultiplier(m, mp());
        apply(WastelineItems.MULTIVITAMINS.get(), m, body(), false, null);
        h.assertTrue(MedicalRules.catchMultiplier(m, mp()) < before, "multivitamins lower the chance of catching disease");
        h.succeed();
    }

    private static void saline(GameTestHelper h) {
        MedicalState m = new MedicalState();
        BodyState b = body();
        b.setBlood(3000f);
        h.assertTrue(apply(WastelineItems.SALINE_BAG.get(), m, b, false, null) == MedicalRules.UseResult.NEEDS_IV_KIT,
                "saline needs an IV kit");
        apply(WastelineItems.SALINE_BAG.get(), m, b, true, null);
        h.assertTrue(b.blood() > 3000f, "saline restores some blood");
        h.succeed();
    }

    private static void bloodTest(GameTestHelper h) {
        MedicalState m = new MedicalState();
        MedicalRules.ensureBloodType(m, mp(), RANDOM);
        h.assertFalse(m.bloodTypeKnown(), "blood type starts unknown");
        apply(WastelineItems.BLOOD_TEST_KIT.get(), m, body(), false, null);
        h.assertTrue(m.bloodTypeKnown(), "a blood test reveals the type");
        h.succeed();
    }

    private static void bloodBag(GameTestHelper h) {
        BodyState donor = body();
        float before = donor.blood();
        MedicalRules.drawBlood(donor, mp());
        h.assertTrue(donor.blood() == before - mp().bloodBagAmount(), "drawing blood costs the donor a bag");
        MedicalState m = new MedicalState();
        m.setBloodType(BloodType.A_POS);
        BodyState patient = body();
        patient.setBlood(3000f);
        h.assertTrue(apply(WastelineItems.BLOOD_BAG.get(), m, patient, false, BloodType.A_POS)
                == MedicalRules.UseResult.NEEDS_IV_KIT, "a transfusion needs an IV kit");
        h.assertTrue(apply(WastelineItems.BLOOD_BAG.get(), m, patient, true, BloodType.O_NEG)
                == MedicalRules.UseResult.APPLIED, "O- blood suits an A+ patient");
        h.assertTrue(patient.blood() == 3000f + mp().bloodBagAmount(), "a compatible transfusion restores a bag of blood");
        h.succeed();
    }

    private static void hemolytic(GameTestHelper h) {
        MedicalState m = new MedicalState();
        m.setBloodType(BloodType.O_NEG);
        BodyState b = body();
        float blood = b.blood();
        MedicalRules.UseResult r = apply(WastelineItems.BLOOD_BAG.get(), m, b, true, BloodType.A_POS);
        h.assertTrue(r == MedicalRules.UseResult.HEMOLYTIC_REACTION, "A+ blood into an O- patient is a hemolytic reaction");
        h.assertTrue(b.blood() < blood && b.shock() >= mp().hemolyticShock(), "a hemolytic reaction costs blood and adds shock");
        h.succeed();
    }

    private static void compatibility(GameTestHelper h) {
        for (BloodType t : BloodType.values()) {
            h.assertTrue(t.canReceiveFrom(BloodType.O_NEG), "O- is the universal donor (" + t.label() + ")");
            h.assertTrue(BloodType.AB_POS.canReceiveFrom(t), "AB+ is the universal recipient (" + t.label() + ")");
            h.assertTrue(t.canReceiveFrom(t), t.label() + " can always receive its own type");
        }
        h.assertFalse(BloodType.A_NEG.canReceiveFrom(BloodType.A_POS), "Rh- cannot receive Rh+");
        h.assertFalse(BloodType.B_POS.canReceiveFrom(BloodType.A_POS), "B cannot receive A");
        h.succeed();
    }

    private static void survivesSave(GameTestHelper h) {
        MedicalState m = new MedicalState();
        m.setBloodType(BloodType.B_NEG);
        m.addWound();
        m.setFracture(MedicalState.Fracture.SPLINTED, 33);
        m.setMedication(WastelineMod.id("antibiotic"), 600);
        m.catchDisease(WastelineMod.id("cholera"));
        var nbt = MedicalState.CODEC.codec().encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, m).getOrThrow();
        MedicalState back = MedicalState.CODEC.codec().parse(net.minecraft.nbt.NbtOps.INSTANCE, nbt).getOrThrow();
        h.assertTrue(back.bloodType().orElse(null) == BloodType.B_NEG && back.wounds().size() == 1
                && back.fracture() == MedicalState.Fracture.SPLINTED && back.fractureTicks() == 33
                && back.onMedication(WastelineMod.id("antibiotic")) && back.has(WastelineMod.id("cholera")),
                "every medical field survives a save and load");
        h.succeed();
    }
}
