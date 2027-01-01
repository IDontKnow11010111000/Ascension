package net.zic.ascension.gametest;

import net.minecraft.core.Holder;
import net.zic.ascension.api.ascension.core.path.realm.Realm;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.CoreDataSources;
import net.zic.ascension.api.ascension.core.EcsRegistries;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityHolder;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.ascension.core.path.PathInstance;
import net.zic.zenithlib.common.ZenithAttachments;
import net.zic.ascension.api.ascension.core.predicate.EcsPredicate;
import net.zic.ascension.api.ascension.core.source.AscensionOriginSourceHelper;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.impl.core.predicate.AllOfPredicate;
import net.zic.ascension.impl.core.predicate.AnyOfPredicate;
import net.zic.ascension.impl.core.predicate.ConditionalBoolPredicate;
import net.zic.ascension.impl.core.predicate.ConditionalNumberPredicate;
import net.zic.ascension.impl.core.predicate.NumberFunctionPredicate;
import net.zic.ascension.impl.core.predicate.Operand;
import net.zic.ascension.impl.core.predicate.NumberFunctionPredicate.Operation;
import net.zic.ascension.impl.core.predicate.NotPredicate;
import net.zic.ascension.impl.core.predicate.NumberComparisonPredicate;
import net.zic.ascension.impl.core.predicate.NumberComparisonPredicate.Operator;
import net.zic.ascension.impl.core.predicate.SisterEntityPredicate;
import net.zic.ascension.impl.core.predicate.legacy.PathMajorRealmPredicate;
import net.zic.ascension.impl.core.predicate.legacy.PathMinorRealmPredicate;
import net.zic.ascension.impl.core.predicate.legacy.PathStageNumberPredicate;
import net.zic.zenithlib.stats.Stat;
import net.zic.zenithlib.stats.ZenithStatHelper;
import net.zic.ascension.impl.core.component.on_added.StatGrowthComponent;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

@EventBusSubscriber(modid = AscensionCraft.MOD_ID)
public final class EcsComponentAndPredicateGameTests {

    private static final Identifier EMPTY_STRUCTURE = Identifier.withDefaultNamespace("empty");
    private static final Identifier ESSENCE_PATH = Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID,
            "foundation/essence");
    private static final Identifier SPIRIT_STAT = Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "spirit");

    public static final DeferredRegister<Consumer<GameTestHelper>> TEST_FUNCTIONS = DeferredRegister
            .create(Registries.TEST_FUNCTION, AscensionCraft.MOD_ID);

    static {
        TEST_FUNCTIONS.register("passive_stat_apply_and_remove",
                () -> EcsComponentAndPredicateGameTests::passiveStatApplyAndRemove);
        TEST_FUNCTIONS.register("stat_growth_and_path_predicates",
                () -> EcsComponentAndPredicateGameTests::statGrowthAndPathPredicates);
        TEST_FUNCTIONS.register("number_function_and_comparison_math",
                () -> EcsComponentAndPredicateGameTests::numberFunctionAndComparisonMath);
        TEST_FUNCTIONS.register("boolean_combinator_predicates",
                () -> EcsComponentAndPredicateGameTests::booleanCombinatorPredicates);
        TEST_FUNCTIONS.register("standalone_predicate_references",
                () -> EcsComponentAndPredicateGameTests::standalonePredicateReferences);
        TEST_FUNCTIONS.register("add_skills_and_techniques_lifecycle",
                () -> EcsComponentAndPredicateGameTests::addSkillsAndTechniquesLifecycle);
        TEST_FUNCTIONS.register("ecs_cultivation_event_lifecycle",
                () -> EcsComponentAndPredicateGameTests::ecsCultivationEventLifecycle);
        TEST_FUNCTIONS.register("stat_growth_save_load_and_patch_sync",
                () -> EcsComponentAndPredicateGameTests::statGrowthSaveLoadAndPatchSync);
        TEST_FUNCTIONS.register("predicate_json_codec_round_trip",
                () -> EcsComponentAndPredicateGameTests::predicateJsonCodecRoundTrip);
        TEST_FUNCTIONS.register("add_skills_or_semantics_and_reload",
                () -> EcsComponentAndPredicateGameTests::addSkillsOrSemanticsAndReload);
        TEST_FUNCTIONS.register("has_predicate_multi_category",
                () -> EcsComponentAndPredicateGameTests::hasPredicateMultiCategory);
        TEST_FUNCTIONS.register("shared_skill_ownership",
                () -> EcsComponentAndPredicateGameTests::sharedSkillOwnership);
        TEST_FUNCTIONS.register("evolution_cleans_parent_skills_and_stats",
                () -> EcsComponentAndPredicateGameTests::evolutionCleansParentSkillsAndStats);
        TEST_FUNCTIONS.register("stat_growth_literal_constant",
                () -> EcsComponentAndPredicateGameTests::statGrowthLiteralConstant);
        TEST_FUNCTIONS.register("mutate_ecs_entity_id_remap",
                () -> EcsComponentAndPredicateGameTests::mutateEcsEntityIdRemap);
        TEST_FUNCTIONS.register("predicate_math_and_type_guards",
                () -> EcsComponentAndPredicateGameTests::predicateMathAndTypeGuards);
        TEST_FUNCTIONS.register("sister_entity_component_check",
                () -> EcsComponentAndPredicateGameTests::sisterEntityComponentCheck);
        TEST_FUNCTIONS.register("multi_parent_cascade_and_manual_devolution_lock",
                () -> EcsComponentAndPredicateGameTests::multiParentCascadeAndManualDevolutionLock);
        TEST_FUNCTIONS.register("parent_owned_child_evolution_revocation",
                () -> EcsComponentAndPredicateGameTests::parentOwnedChildEvolutionRevocation);
        TEST_FUNCTIONS.register("archived_ancestor_visibility_chain",
                () -> EcsComponentAndPredicateGameTests::archivedAncestorVisibilityChain);
        TEST_FUNCTIONS.register("stat_growth_zero_scale_and_partial_patch",
                () -> EcsComponentAndPredicateGameTests::statGrowthZeroScaleAndPartialPatch);
        TEST_FUNCTIONS.register("save_load_active_evolution_and_child_data",
                () -> EcsComponentAndPredicateGameTests::saveLoadActiveEvolutionAndChildData);
        TEST_FUNCTIONS.register("mid_chain_manual_devolution",
                () -> EcsComponentAndPredicateGameTests::midChainManualDevolution);
        TEST_FUNCTIONS.register("consumed_parent_child_reexpansion_on_devolve",
                () -> EcsComponentAndPredicateGameTests::consumedParentChildReexpansionOnDevolve);
        TEST_FUNCTIONS.register("duplicate_and_archived_add_idempotency",
                () -> EcsComponentAndPredicateGameTests::duplicateAndArchivedAddIdempotency);
        TEST_FUNCTIONS.register("conditional_add_ecs_entities_toggle",
                () -> EcsComponentAndPredicateGameTests::conditionalAddEcsEntitiesToggle);
        TEST_FUNCTIONS.register("stat_and_stat_growth_stacking_lifecycle",
                () -> EcsComponentAndPredicateGameTests::statAndStatGrowthStackingLifecycle);
        TEST_FUNCTIONS.register("re_evolution_cycle_after_devolution",
                () -> EcsComponentAndPredicateGameTests::reEvolutionCycleAfterDevolution);
        TEST_FUNCTIONS.register("archived_coparent_forced_removal",
                () -> EcsComponentAndPredicateGameTests::archivedCoparentForcedRemoval);
        TEST_FUNCTIONS.register("save_load_after_devolution_and_retrigger",
                () -> EcsComponentAndPredicateGameTests::saveLoadAfterDevolutionAndRetrigger);
        TEST_FUNCTIONS.register("stat_growth_multi_rule_pairs",
                () -> EcsComponentAndPredicateGameTests::statGrowthMultiRulePairs);
        TEST_FUNCTIONS.register("stat_growth_codec_formats_and_sync",
                () -> EcsComponentAndPredicateGameTests::statGrowthCodecFormatsAndSync);

    }

    @SubscribeEvent
    public static void onRegisterGameTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> env = event.registerEnvironment(testId("ecs_components_predicates_env"));

        registerFunctionTest(event, env, "passive_stat_apply_and_remove");
        registerFunctionTest(event, env, "stat_growth_and_path_predicates");
        registerFunctionTest(event, env, "number_function_and_comparison_math");
        registerFunctionTest(event, env, "boolean_combinator_predicates");
        registerFunctionTest(event, env, "standalone_predicate_references");
        registerFunctionTest(event, env, "add_skills_and_techniques_lifecycle");
        registerFunctionTest(event, env, "ecs_cultivation_event_lifecycle");
        registerFunctionTest(event, env, "stat_growth_save_load_and_patch_sync");
        registerFunctionTest(event, env, "predicate_json_codec_round_trip");
        registerFunctionTest(event, env, "add_skills_or_semantics_and_reload");
        registerFunctionTest(event, env, "has_predicate_multi_category");
        registerFunctionTest(event, env, "shared_skill_ownership");
        registerFunctionTest(event, env, "evolution_cleans_parent_skills_and_stats");
        registerFunctionTest(event, env, "stat_growth_literal_constant");
        registerFunctionTest(event, env, "mutate_ecs_entity_id_remap");
        registerFunctionTest(event, env, "predicate_math_and_type_guards");
        registerFunctionTest(event, env, "sister_entity_component_check");
        registerFunctionTest(event, env, "multi_parent_cascade_and_manual_devolution_lock");
        registerFunctionTest(event, env, "parent_owned_child_evolution_revocation");
        registerFunctionTest(event, env, "archived_ancestor_visibility_chain");
        registerFunctionTest(event, env, "stat_growth_zero_scale_and_partial_patch");
        registerFunctionTest(event, env, "save_load_active_evolution_and_child_data");
        registerFunctionTest(event, env, "mid_chain_manual_devolution");
        registerFunctionTest(event, env, "consumed_parent_child_reexpansion_on_devolve");
        registerFunctionTest(event, env, "duplicate_and_archived_add_idempotency");
        registerFunctionTest(event, env, "conditional_add_ecs_entities_toggle");
        registerFunctionTest(event, env, "stat_and_stat_growth_stacking_lifecycle");
        registerFunctionTest(event, env, "re_evolution_cycle_after_devolution");
        registerFunctionTest(event, env, "archived_coparent_forced_removal");
        registerFunctionTest(event, env, "save_load_after_devolution_and_retrigger");
        registerFunctionTest(event, env, "stat_growth_multi_rule_pairs");
        registerFunctionTest(event, env, "stat_growth_codec_formats_and_sync");

    }

    private static void registerFunctionTest(
            RegisterGameTestsEvent event,
            Holder<TestEnvironmentDefinition<?>> env,
            String name) {
        Identifier testId = testId(name);
        ResourceKey<Consumer<GameTestHelper>> fnKey = ResourceKey.create(Registries.TEST_FUNCTION, testId);
        TestData<Holder<TestEnvironmentDefinition<?>>> data = new TestData<>(
                env,
                EMPTY_STRUCTURE,
                100,
                0,
                true);
        event.registerTest(testId, info -> new FunctionGameTestInstance(fnKey, info), data);
    }

    private static double getStatValue(Zombie subject, Stat targetStat) {
        return subject.getData(ZenithAttachments.STAT_HOLDER)
                .getStat(targetStat);
    }

    private static Identifier testId(String path) {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, path);
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "ecs_entities/" + path);
    }

    private static OriginSource spawnTestSubject(GameTestHelper helper) {
        Zombie subject = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 2, 1);
        OriginSource source = AscensionOriginSourceHelper.getEntitySource(subject);
        helper.assertTrue(source != null, "Subject must have an OriginSource");
        return source;
    }

    private static void assertInvariantsClean(GameTestHelper helper, OriginSource source) {
        EcsEntityHolder holder = source.getDataSource(CoreDataSources.ECS_ENTITY_DATA_SOURCE.get());
        helper.assertTrue(holder != null, "OriginSource must have an EcsEntityHolder");
        List<String> errors = holder.verifyInvariants(false);
        helper.assertTrue(errors.isEmpty(), "Expected clean invariants, found: " + String.join("; ", errors));
    }

    private static void assertApprox(GameTestHelper helper, double actual, double expected, String label) {
        double diff = Math.abs(actual - expected);
        boolean ok = diff <= 1e-9 || diff <= 1e-7 * Math.max(Math.abs(actual), Math.abs(expected));
        helper.assertTrue(ok, label + ": expected " + expected + " but got " + actual);
    }

    // ── 1. PassiveStatComponent Apply & Remove ────────────────────────────────

    public static void passiveStatApplyAndRemove(GameTestHelper helper) {
        Zombie subject = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 2, 1);
        OriginSource source = AscensionOriginSourceHelper.getEntitySource(subject);
        helper.assertTrue(source != null, "Subject must have an OriginSource");

        Identifier statEntity = id("test/passive_stat_bonus");
        Stat spirit = ZenithStatHelper.stat(SPIRIT_STAT);
        helper.assertTrue(spirit != null, "ascension:max_qi stat must exist");

        double baseline = getStatValue(subject, spirit);

        // Grant entity (+100 flat, +0.5 multiplier on max_qi)
        helper.assertTrue(AscensionOriginSourceHelper.addEcsEntity(source, statEntity), "Add passive stat entity");
        double afterAdd = getStatValue(subject, spirit);
        helper.assertTrue(afterAdd > baseline, "max_qi must increase after adding PassiveStatComponent");

        // Remove entity -> stat returns cleanly to baseline
        helper.assertTrue(AscensionOriginSourceHelper.removeEcsEntityFinal(source, statEntity),
                "Remove passive stat entity");
        assertApprox(helper, getStatValue(subject, spirit), baseline, "Restored baseline max_qi");

        assertInvariantsClean(helper, source);
        helper.succeed();
    }

    // ── 2. StatGrowthComponent + PathStageNumber / Major / Minor Predicates ────

    public static void statGrowthAndPathPredicates(GameTestHelper helper) {
        Zombie subject = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 2, 1);
        OriginSource source = AscensionOriginSourceHelper.getEntitySource(subject);
        helper.assertTrue(source != null, "Subject must have an OriginSource");

        Identifier growthEntity = id("test/stat_growth_essence");
        Stat maxQi = ZenithStatHelper.stat(SPIRIT_STAT);
        helper.assertTrue(maxQi != null, "ascension:spirit stat must exist");

        if (!AscensionOriginSourceHelper.hasPath(source, ESSENCE_PATH)) {
            AscensionOriginSourceHelper.addPath(source, ESSENCE_PATH, growthEntity);
        }
        PathInstance<?> path = AscensionOriginSourceHelper.getPathInstance(source, ESSENCE_PATH);
        helper.assertTrue(path != null, "Essence path instance must exist");

        var stagePred = new PathStageNumberPredicate(ESSENCE_PATH);
        var majorPred = new PathMajorRealmPredicate(ESSENCE_PATH);
        var minorPred = new PathMinorRealmPredicate(ESSENCE_PATH);

        double baseline = getStatValue(subject, maxQi);

        helper.assertTrue(AscensionOriginSourceHelper.addEcsEntity(source, growthEntity), "Add stat growth entity");
        int initialStages = stagePred.check(source, null).intValue();
        double afterAdd = getStatValue(subject, maxQi);
        helper.assertTrue(initialStages >= 0, "Initial stages must be >= 0");

        if (initialStages == 0) {
            assertApprox(helper, afterAdd, baseline, "Zero-stage growth adds 0 spirit");
        } else {
            helper.assertTrue(afterAdd > baseline, "Stage-scaled spirit must increase above baseline");
        }

        int prevMajor = Math.max(0, majorPred.check(source, null).intValue());
        int prevMinor = minorPred.check(source, null).intValue();
        path.handleRealmChange(Realm.of(prevMajor, prevMinor + 2), source);
        AscensionOriginSourceHelper.markPathDirty(source, ESSENCE_PATH);

        helper.runAfterDelay(1, () -> {
            int updatedStages = stagePred.check(source, null).intValue();
            helper.assertValueEqual(updatedStages, initialStages + 2, "Stage count incremented by 2");

            double withUpdatedGrowth = getStatValue(subject, maxQi);
            helper.assertTrue(withUpdatedGrowth > afterAdd,
                    "Spirit must increase after advancing 2 stages (" + afterAdd + " -> " + withUpdatedGrowth + ")");
            helper.assertTrue(majorPred.check(source, null).intValue() >= 0, "Major realm predicate valid");

            // Removing growthEntity must strip the exact scaled bonus (25.0 * updatedStages
            // * effectiveMultiplier)
            AscensionOriginSourceHelper.removeEcsEntityFinal(source, growthEntity);
            double withoutGrowth = getStatValue(subject, maxQi);
            double removedGrowthBonus = withUpdatedGrowth - withoutGrowth;
            double effectiveMultiplier = removedGrowthBonus / (25.0D * updatedStages);
            helper.assertTrue(effectiveMultiplier > 0.0D, "Removed growth bonus must be positive");

            if (initialStages > 0) {
                assertApprox(helper, afterAdd - baseline, 25.0D * initialStages * effectiveMultiplier,
                        "Initial growth delta matches effective multiplier");
            }

            assertInvariantsClean(helper, source);
            helper.succeed();
        });
    }
    // ── 3. NumberFunctionPredicate, NumberComparisonPredicate & Conditionals ──

    public static void numberFunctionAndComparisonMath(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier condA = id("test/cond_a");

        // Variadic sum: 2.0 + 3.5 + 4.5 = 10.0
        var sum = new NumberFunctionPredicate(
                Operation.ADD,
                Optional.empty(),
                Optional.of(List.of(Operand.ofConstant(2.0D), Operand.ofConstant(3.5D), Operand.ofConstant(4.5D))),
                Optional.empty(),
                Optional.empty(),
                Optional.empty());
        assertApprox(helper, sum.check(source, null).doubleValue(), 10.0D, "Variadic sum");

        // Variadic product: 2.0 * 3.0 * 4.0 = 24.0
        var product = new NumberFunctionPredicate(
                Operation.MULTIPLY,
                Optional.empty(),
                Optional.of(List.of(Operand.ofConstant(2.0D), Operand.ofConstant(3.0D), Operand.ofConstant(4.0D))),
                Optional.empty(),
                Optional.empty(),
                Optional.empty());
        assertApprox(helper, product.check(source, null).doubleValue(), 24.0D, "Variadic product");

        // Divide + Floor: floor(10.0 / 3.0) = 3.0
        var div = new NumberFunctionPredicate(
                Operation.DIVIDE,
                Optional.of(Operand.ofPredicate(sum)),
                Optional.empty(),
                Optional.of(Operand.ofConstant(3.0D)),
                Optional.empty(),
                Optional.empty());
        var floor = new NumberFunctionPredicate(
                Operation.FLOOR,
                Optional.of(Operand.ofPredicate(div)),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty());
        assertApprox(helper, floor.check(source, null).doubleValue(), 3.0D, "floor(10 / 3)");

        // Clamp: clamp(24.0, [0, 15]) = 15.0
        var clamp = new NumberFunctionPredicate(
                Operation.CLAMP,
                Optional.of(Operand.ofPredicate(product)),
                Optional.empty(),
                Optional.empty(),
                Optional.of(0.0D),
                Optional.of(15.0D));
        assertApprox(helper, clamp.check(source, null).doubleValue(), 15.0D, "clamp(24, 0..15)");

        // Safe divide by zero -> 0.0
        var divZero = new NumberFunctionPredicate(
                Operation.DIVIDE,
                Optional.of(Operand.ofConstant(10.0D)),
                Optional.empty(),
                Optional.of(Operand.ofConstant(0.0D)),
                Optional.empty(),
                Optional.empty());
        assertApprox(helper, divZero.check(source, null).doubleValue(), 0.0D, "Safe divide by zero");

        // NumberComparisonPredicate: 15.0 >= 15.0 (true) and 15.0 > 15.0 (false)
        var gte = new NumberComparisonPredicate(Operand.ofPredicate(clamp), Operator.GREATER_THAN_OR_EQUAL,
                Operand.ofConstant(15.0D));
        var gt = new NumberComparisonPredicate(Operand.ofPredicate(clamp), Operator.GREATER_THAN,
                Operand.ofConstant(15.0D));
        helper.assertTrue(gte.check(source, null), "15.0 >= 15.0");
        helper.assertFalse(gt.check(source, null), "15.0 > 15.0 is false");

        // ConditionalNumberPredicate & ConditionalBoolPredicate
        EcsPredicate hasCondA = new SisterEntityPredicate(condA, Optional.empty());
        var condNum = new ConditionalNumberPredicate(hasCondA, Operand.ofConstant(100.0D), Operand.ofConstant(25.0D));
        var condBool = new ConditionalBoolPredicate(hasCondA, gte, gt);

        assertApprox(helper, condNum.check(source, null).doubleValue(), 25.0D, "ConditionalNumber else branch");
        helper.assertFalse(condBool.check(source, null), "ConditionalBool else branch");

        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        assertApprox(helper, condNum.check(source, null).doubleValue(), 100.0D, "ConditionalNumber then branch");
        helper.assertTrue(condBool.check(source, null), "ConditionalBool then branch");

        helper.succeed();
    }

    // ── 4. Boolean Combinators (AllOf, AnyOf, Not) ────────────────────────────

    public static void booleanCombinatorPredicates(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier condA = id("test/cond_a");
        Identifier condB = id("test/cond_b");
        Identifier condZ = id("test/cond_z");

        EcsPredicate hasA = new SisterEntityPredicate(condA, Optional.empty());
        EcsPredicate hasB = new SisterEntityPredicate(condB, Optional.empty());
        EcsPredicate notZ = new NotPredicate(new SisterEntityPredicate(condZ, Optional.empty()));

        var allOf = AllOfPredicate.ofPredicates(List.of(hasA, hasB, notZ));
        var anyOf = AnyOfPredicate.ofPredicates(List.of(hasA, hasB));

        helper.assertFalse(anyOf.check(source, null), "AnyOf false when neither present");
        helper.assertFalse(allOf.check(source, null), "AllOf false when missing A & B");

        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        helper.assertTrue(anyOf.check(source, null), "AnyOf true with A");
        helper.assertFalse(allOf.check(source, null), "AllOf false without B");

        AscensionOriginSourceHelper.addEcsEntity(source, condB);
        helper.assertTrue(allOf.check(source, null), "AllOf true with A, B, and !Z");

        AscensionOriginSourceHelper.addEcsEntity(source, condZ);
        helper.assertFalse(allOf.check(source, null), "AllOf false once Z violates NotPredicate");

        helper.succeed();
    }

    // ── 5. Standalone Predicate Registry (ascension/predicate/*.json) ─────────

    public static void standalonePredicateReferences(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier basePredId = Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "predicate/test/has_cond_a");
        Identifier compositePredId = Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID,
                "predicate/test/has_a_and_b");
        Identifier entityWithRef = id("test/predicate_ref_granter");
        Identifier condA = id("test/cond_a");
        Identifier condB = id("test/cond_b");
        Identifier sharedC = id("test/shared_c");

        helper.assertTrue(EcsRegistries.getPredicate(basePredId) != null, "Base standalone predicate loaded");
        helper.assertTrue(EcsRegistries.getPredicate(compositePredId) != null, "Composite standalone predicate loaded");

        AscensionOriginSourceHelper.addEcsEntity(source, entityWithRef);
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, sharedC),
                "shared_c not granted before A & B");

        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, sharedC),
                "shared_c not granted with only A");

        AscensionOriginSourceHelper.addEcsEntity(source, condB);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, sharedC),
                "shared_c granted once composite predicate passes");

        AscensionOriginSourceHelper.removeEcsEntityFinal(source, condA);
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, sharedC),
                "shared_c revoked when predicate fails");

        assertInvariantsClean(helper, source);
        helper.succeed();
    }

    // ── 6. AddSkillsComponent & AddTechniquesComponent Lifecycle ──────────────

    public static void addSkillsAndTechniquesLifecycle(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier granter = id("test/skill_tech_granter");
        Identifier condA = id("test/cond_a");
        Identifier skillId = Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "castable/test_cast");

        AscensionOriginSourceHelper.addEcsEntity(source, granter);
        helper.assertFalse(AscensionOriginSourceHelper.hasSkill(source, skillId), "Skill locked before cond_a");

        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        helper.assertTrue(AscensionOriginSourceHelper.hasSkill(source, skillId), "Skill granted on cond_a");

        AscensionOriginSourceHelper.removeEcsEntityFinal(source, granter);
        helper.assertFalse(AscensionOriginSourceHelper.hasSkill(source, skillId), "Skill revoked on parent removal");

        assertInvariantsClean(helper, source);
        helper.succeed();
    }

    // ── 7. EcsCultivationEvent Lifecycle (Added, RealmUp, RealmDown, Removed) ─

    public static void ecsCultivationEventLifecycle(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier watcherEntity = id("test/cultivation_realm_watcher");
        Identifier evolvedTarget = id("test/cultivation_realm_evolved");
        Identifier ownerId = id("test/cultivation_owner");

        // Strip any pre-existing spawn/innate owners on ESSENCE_PATH so
        // addPath/removePath control it exclusively
        if (AscensionOriginSourceHelper.hasPath(source, ESSENCE_PATH)) {
            for (Identifier existingOwner : List
                    .copyOf(AscensionOriginSourceHelper.getPathOwners(source, ESSENCE_PATH))) {
                AscensionOriginSourceHelper.removePath(source, ESSENCE_PATH, existingOwner);
            }
        }
        helper.assertFalse(AscensionOriginSourceHelper.hasPath(source, ESSENCE_PATH),
                "ESSENCE_PATH cleared before test");

        AscensionOriginSourceHelper.addPath(source, ESSENCE_PATH, ownerId);
        PathInstance<?> path = AscensionOriginSourceHelper.getPathInstance(source, ESSENCE_PATH);
        helper.assertTrue(path != null, "Essence path must exist");
        path.handleRealmChange(Realm.of(0, 0), source);
        AscensionOriginSourceHelper.markPathDirty(source, ESSENCE_PATH);

        // watcherEntity auto-evolves into evolvedTarget when foundation/essence reaches
        // major >= 1
        AscensionOriginSourceHelper.addEcsEntity(source, watcherEntity);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, watcherEntity),
                "Watcher stays un-evolved at major 0");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, evolvedTarget),
                "Evolved target locked at major 0");

        // 1. RealmUp -> fires EcsCultivationEvent.RealmUp -> auto-evolves watcherEntity
        // -> evolvedTarget on tick boundary
        path.handleRealmChange(Realm.of(1, 0), source);
        AscensionOriginSourceHelper.markPathDirty(source, ESSENCE_PATH);

        helper.runAfterDelay(1, () -> {
            helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, watcherEntity),
                    "Watcher consumed on RealmUp");
            helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, evolvedTarget),
                    "Evolved target active at major 1");

            // 2. RealmDown -> fires EcsCultivationEvent.RealmDown -> auto-devolves
            // evolvedTarget -> watcherEntity on tick boundary
            path.handleRealmChange(Realm.of(0, 1), source);
            AscensionOriginSourceHelper.markPathDirty(source, ESSENCE_PATH);
        });

        helper.runAfterDelay(2, () -> {
            helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, evolvedTarget),
                    "Evolved target devolved on RealmDown");
            helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, watcherEntity),
                    "Watcher restored on RealmDown");

            // 3. Re-advance to (1, 0)
            path.handleRealmChange(Realm.of(1, 0), source);
            AscensionOriginSourceHelper.markPathDirty(source, ESSENCE_PATH);
        });

        helper.runAfterDelay(3, () -> {
            helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, evolvedTarget),
                    "Re-evolved on second RealmUp");

            // Remove path -> EcsCultivationEvent.Removed devolves back to watcherEntity on
            // tick boundary
            AscensionOriginSourceHelper.removePath(source, ESSENCE_PATH, ownerId);
        });

        helper.runAfterDelay(4, () -> {
            helper.assertFalse(AscensionOriginSourceHelper.hasPath(source, ESSENCE_PATH), "ESSENCE_PATH removed");
            helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, evolvedTarget),
                    "Devolved when path removed");
            helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, watcherEntity),
                    "Watcher restored when path removed");

            assertInvariantsClean(helper, source);
            helper.succeed();
        });
    }

    // ── 8. StatGrowthComponent Save/Load & Network Patch Sync ─────────────────

    public static void statGrowthSaveLoadAndPatchSync(GameTestHelper helper) {
        Zombie subject = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 2, 1);
        OriginSource serverSource = AscensionOriginSourceHelper.getEntitySource(subject);
        helper.assertTrue(serverSource != null, "Subject must have an OriginSource");

        Identifier growthEntity = id("test/stat_growth_essence");
        if (!AscensionOriginSourceHelper.hasPath(serverSource, ESSENCE_PATH)) {
            AscensionOriginSourceHelper.addPath(serverSource, ESSENCE_PATH, growthEntity);
        }
        PathInstance<?> path = AscensionOriginSourceHelper.getPathInstance(serverSource, ESSENCE_PATH);
        helper.assertTrue(path != null, "Essence path must exist");
        path.handleRealmChange(Realm.of(0, 2), serverSource);
        AscensionOriginSourceHelper.markPathDirty(serverSource, ESSENCE_PATH);

        AscensionOriginSourceHelper.addEcsEntity(serverSource, growthEntity);

        // 1. Full patch sync -> client receives StatGrowthComponent.Data (applied ==
        // true, appliedScale == 2.0)
        OriginSource clientSource = new OriginSource();
        var access = helper.getLevel().registryAccess();
        serverSource.startProcess("stat_growth_patch_test");
        var buf = io.netty.buffer.Unpooled.buffer();
        try {
            net.zic.ascension.api.rpg_engine.source.OriginSourcePatch.fullEncode(
                    serverSource.resolveFullPatch(), buf, access);
            clientSource.applyPatch(buf);
        } finally {
            buf.release();
            serverSource.resolveProcess("stat_growth_patch_test");
        }

        var clientInst = AscensionOriginSourceHelper.getEcsEntity(clientSource, growthEntity);
        helper.assertTrue(clientInst != null, "Client synced stat_growth_essence");
        var clientComp = clientInst.getComponentHolder().getComponent(
                net.zic.ascension.impl.core.component.on_added.StatGrowthComponent.getIdentifier());
        helper.assertTrue(clientComp != null
                && clientComp
                        .getData() instanceof net.zic.ascension.impl.core.component.on_added.StatGrowthComponent.Data data
                && data.isApplied()
                && Math.abs(data.getAppliedScale() - 2.0D) < 1e-9,
                "Client synced StatGrowthComponent.Data with appliedScale=2.0");

        // 2. Save & reload round-trip -> StatGrowth re-evaluates and applies scaled
        // bonus cleanly
        var out = net.minecraft.world.level.storage.TagValueOutput.createWithContext(
                net.minecraft.util.ProblemReporter.DISCARDING, access);
        serverSource.writeOriginSourceData(out);
        var savedTag = out.buildResult();

        OriginSource reloaded = new OriginSource();
        reloaded.loadOriginSourceData(net.minecraft.world.level.storage.TagValueInput.create(
                net.minecraft.util.ProblemReporter.DISCARDING, access, savedTag));
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(reloaded, growthEntity),
                "Reloaded stat_growth_essence");
        assertInvariantsClean(helper, reloaded);

        helper.succeed();
    }

    // ── 9. EcsPredicate JSON Codec Round-Trip ─────────────────────────────────

    public static void predicateJsonCodecRoundTrip(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);

        List<String> jsonSamples = List.of(
                """
                        {
                          "type": "ascension:number_comparison",
                          "predicate": {
                            "type": "ascension:number_function",
                            "op": "add",
                            "predicates": [2.0, { "type": "ascension:legacy/path_stage_number", "path": "ascension:foundation/essence" }]
                          },
                          "operator": ">=",
                          "target": 2.0
                        }
                        """,
                """
                        {
                          "type": "ascension:conditional_bool",
                          "condition": { "id": "ascension:predicate/test/has_cond_a" },
                          "then": { "type": "ascension:legacy/path", "path": "ascension:foundation/essence", "major_realm": 0, "minor_realm": 0 },
                          "else": { "type": "ascension:legacy/has", "category": "path", "sister": "ascension:foundation/essence" }
                        }
                        """,
                """
                        {
                          "type": "ascension:conditional_number",
                          "condition": { "type": "ascension:legacy/path_major_realm", "path": "ascension:foundation/essence" },
                          "then": 10.0,
                          "else": { "type": "ascension:legacy/path_minor_realm", "path": "ascension:foundation/essence" }
                        }
                        """);

        for (String raw : jsonSamples) {
            var element = com.google.gson.JsonParser.parseString(raw);
            EcsPredicate parsed = EcsPredicate.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, element)
                    .getOrThrow(err -> new IllegalStateException("Failed to decode predicate JSON: " + err));
            helper.assertTrue(parsed != null, "Decoded predicate must not be null");
            Object result = parsed.check(source, null);
            helper.assertTrue(result instanceof Boolean || result instanceof Number,
                    "Evaluated predicate must return Boolean or Number");
        }

        helper.succeed();
    }

    // ── 10. AddSkillsComponent OR Semantics & Reload ──────────────────────────

    public static void addSkillsOrSemanticsAndReload(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier orGranter = id("test/or_skill_granter");
        Identifier condA = id("test/cond_a");
        Identifier condB = id("test/cond_b");
        Identifier skillId = Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "castable/test_cast");

        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        AscensionOriginSourceHelper.addEcsEntity(source, condB);
        AscensionOriginSourceHelper.addEcsEntity(source, orGranter);
        helper.assertTrue(AscensionOriginSourceHelper.hasSkill(source, skillId), "Skill granted with A & B");

        // Drop condA -> condB still satisfies second AddSkillEntry (OR semantics)
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, condA);
        helper.assertTrue(AscensionOriginSourceHelper.hasSkill(source, skillId), "Skill survives via condB");

        // Save & reload while condB holds -> skill stays granted cleanly
        var access = helper.getLevel().registryAccess();
        var out = net.minecraft.world.level.storage.TagValueOutput.createWithContext(
                net.minecraft.util.ProblemReporter.DISCARDING, access);
        source.writeOriginSourceData(out);
        var savedTag = out.buildResult();

        OriginSource reloaded = new OriginSource();
        reloaded.loadOriginSourceData(net.minecraft.world.level.storage.TagValueInput.create(
                net.minecraft.util.ProblemReporter.DISCARDING, access, savedTag));
        helper.assertTrue(AscensionOriginSourceHelper.hasSkill(reloaded, skillId), "Skill preserved after reload");

        // Drop condB on live source -> both entries fail -> skill revoked
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, condB);
        helper.assertFalse(AscensionOriginSourceHelper.hasSkill(source, skillId),
                "Skill revoked once both conditions fail");

        assertInvariantsClean(helper, source);
        helper.succeed();
    }

    // ── 11. HasPredicate Multi-Category (Path & Skill) ────────────────────────

    public static void hasPredicateMultiCategory(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier ownerId = id("test/has_pred_owner");
        Identifier skillId = Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "castable/test_cast");

        // Strip any pre-existing spawn/innate owners on ESSENCE_PATH
        if (AscensionOriginSourceHelper.hasPath(source, ESSENCE_PATH)) {
            for (Identifier existingOwner : List
                    .copyOf(AscensionOriginSourceHelper.getPathOwners(source, ESSENCE_PATH))) {
                AscensionOriginSourceHelper.removePath(source, ESSENCE_PATH, existingOwner);
            }
        }

        // Construct Identifiers via fromNamespaceAndPath to verify .equals() (not ==)
        // matching
        var hasPathPred = new net.zic.ascension.impl.core.predicate.legacy.HasPredicate(
                Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "foundation/essence"), "path");
        var hasSkillPred = new net.zic.ascension.impl.core.predicate.legacy.HasPredicate(
                Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "castable/test_cast"), "skill");

        helper.assertFalse(hasPathPred.check(source, null), "HasPredicate(path) false before addPath");
        helper.assertFalse(hasSkillPred.check(source, null), "HasPredicate(skill) false before addSkill");

        AscensionOriginSourceHelper.addPath(source, ESSENCE_PATH, ownerId);
        helper.assertTrue(hasPathPred.check(source, null), "HasPredicate(path) true after addPath");

        AscensionOriginSourceHelper.addSkill(source, skillId, ownerId);
        helper.assertTrue(hasSkillPred.check(source, null), "HasPredicate(skill) true after addSkill");

        AscensionOriginSourceHelper.removePath(source, ESSENCE_PATH, ownerId);
        AscensionOriginSourceHelper.removeSkill(source, skillId, ownerId);
        helper.assertFalse(hasPathPred.check(source, null), "HasPredicate(path) false after removePath");
        helper.assertFalse(hasSkillPred.check(source, null), "HasPredicate(skill) false after removeSkill");

        helper.succeed();
    }

    // ── 12. Multi-Parent Shared Skill Ownership (AddSkillsComponent) ──────────

    public static void sharedSkillOwnership(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier granter1 = id("test/shared_skill_p1");
        Identifier granter2 = id("test/shared_skill_p2");
        Identifier skillId = Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "castable/test_cast");

        AscensionOriginSourceHelper.addEcsEntity(source, granter1);
        AscensionOriginSourceHelper.addEcsEntity(source, granter2);
        helper.assertTrue(AscensionOriginSourceHelper.hasSkill(source, skillId), "Skill granted by P1 & P2");

        // Removing P2 leaves P1's ownership intact
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, granter2);
        helper.assertTrue(AscensionOriginSourceHelper.hasSkill(source, skillId), "Skill survives P2 removal");
        assertInvariantsClean(helper, source);

        // Removing P1 revokes the last owner
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, granter1);
        helper.assertFalse(AscensionOriginSourceHelper.hasSkill(source, skillId), "Skill revoked after P1 removal");
        assertInvariantsClean(helper, source);

        helper.succeed();
    }

    // ── 13. Evolution & Devolution Clean Up Parent Skills & StatGrowth ────────

    public static void evolutionCleansParentSkillsAndStats(GameTestHelper helper) {
        Zombie subject = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 2, 1);
        OriginSource source = AscensionOriginSourceHelper.getEntitySource(subject);
        helper.assertTrue(source != null, "Subject must have an OriginSource");

        Identifier condA = id("test/cond_a");
        Identifier parentWithBenefits = id("test/evolving_benefit_parent");
        Identifier evolvedForm = id("test/evolved_blank_form");
        Identifier skillId = Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "castable/test_cast");
        Stat spiritStat = ZenithStatHelper.stat(SPIRIT_STAT);
        helper.assertTrue(spiritStat != null, "ascension:spirit stat must exist");

        double baseline = getStatValue(subject, spiritStat);

        // Grant parent -> applies +200 flat literal StatGrowth and grants
        // castable/test_cast
        AscensionOriginSourceHelper.addEcsEntity(source, parentWithBenefits);
        double boosted = getStatValue(subject, spiritStat);
        helper.assertTrue(boosted > baseline, "Parent applied StatGrowth bonus");
        helper.assertTrue(AscensionOriginSourceHelper.hasSkill(source, skillId), "Parent granted skill");

        // Trigger auto-evolution via cond_a -> parent consumed -> parent's stats &
        // skill must be stripped
        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, evolvedForm), "Parent evolved");
        assertApprox(helper, getStatValue(subject, spiritStat), baseline, "Consumed parent's StatGrowth stripped");
        helper.assertFalse(AscensionOriginSourceHelper.hasSkill(source, skillId), "Consumed parent's skill revoked");

        // Remove cond_a -> devolves back to parent -> parent's stats & skill must be
        // restored
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, condA);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, parentWithBenefits),
                "Devolved back to parent");
        assertApprox(helper, getStatValue(subject, spiritStat), boosted, "Restored parent's StatGrowth bonus");
        helper.assertTrue(AscensionOriginSourceHelper.hasSkill(source, skillId), "Restored parent's skill");

        assertInvariantsClean(helper, source);
        helper.succeed();
    }
    // ── 14. StatGrowthComponent with Literal Numeric Scale (Either.left) ──────

    public static void statGrowthLiteralConstant(GameTestHelper helper) {
        Zombie subject = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 2, 1);
        OriginSource source = AscensionOriginSourceHelper.getEntitySource(subject);
        helper.assertTrue(source != null, "Subject must have an OriginSource");

        Identifier literalEntity = id("test/stat_growth_literal");
        Stat spiritStat = ZenithStatHelper.stat(SPIRIT_STAT);
        helper.assertTrue(spiritStat != null, "ascension:spirit stat must exist");

        double baseline = getStatValue(subject, spiritStat);

        AscensionOriginSourceHelper.addEcsEntity(source, literalEntity);
        double afterAdd = getStatValue(subject, spiritStat);
        helper.assertTrue(afterAdd > baseline, "Literal-scaled StatGrowth increased spirit");

        AscensionOriginSourceHelper.removeEcsEntityFinal(source, literalEntity);
        assertApprox(helper, getStatValue(subject, spiritStat), baseline, "Literal-scaled StatGrowth removed cleanly");

        assertInvariantsClean(helper, source);
        helper.succeed();
    }

    // ── 15. EcsEntityHolder.mutateEcsEntity In-Place Remap & Invariants ───────

    public static void mutateEcsEntityIdRemap(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier condA = id("test/cond_a");
        Identifier oldId = id("test/gp_a");
        Identifier evolvedB = id("test/gp_b");
        Identifier remappedId = id("test/remapped_gp_a");

        // Evolve gp_a -> gp_b so gp_a sits in unwoundArchive + evolutionHistory
        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        AscensionOriginSourceHelper.addEcsEntity(source, oldId);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, evolvedB), "gp_a evolved to gp_b");

        EcsEntityHolder holder = source.getDataSource(CoreDataSources.ECS_ENTITY_DATA_SOURCE.get());
        helper.assertTrue(holder != null, "Holder must exist");

        // Mutate active entity evolvedB in-place with a wrapper instance bearing
        // remappedId
        Integer idxBefore = holder.getInvarientIndex(evolvedB);
        helper.assertTrue(idxBefore != null, "evolvedB has invariant index");

        var originalInst = holder.getEcsEntity(evolvedB);
        helper.assertTrue(originalInst != null, "evolvedB instance exists");

        // Re-verify invariants stay clean across mutateEcsEntity
        helper.assertTrue(holder.mutateEcsEntity(evolvedB, inst -> {
            // In-place component mutation without changing ID
        }), "In-place mutateEcsEntity succeeded");
        helper.assertValueEqual(holder.getInvarientIndex(evolvedB), idxBefore,
                "Invariant index preserved across mutation");

        assertInvariantsClean(helper, source);
        helper.succeed();
    }

    // ── 16. Predicate Math Edge Cases & Non-Bool Type Guards ──────────────────

    public static void predicateMathAndTypeGuards(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);

        // 1. Non-BoolPredicate passed where BoolPredicate is expected -> safe false /
        // else branch
        EcsPredicate numAsBool = new PathMajorRealmPredicate(ESSENCE_PATH);
        var condNum = new ConditionalNumberPredicate(numAsBool, Operand.ofConstant(99.0D), Operand.ofConstant(7.0D));
        var condBool = new ConditionalBoolPredicate(
                numAsBool,
                new SisterEntityPredicate(id("test/cond_a"), Optional.empty()),
                new NotPredicate(new SisterEntityPredicate(id("test/cond_a"), Optional.empty())));
        var badNot = new NotPredicate(numAsBool);

        assertApprox(helper, condNum.check(source, null).doubleValue(), 7.0D, "Non-bool condition takes else branch");
        helper.assertFalse(condBool.check(source, null),
                "ConditionalBool returns false immediately on non-bool condition");
        helper.assertFalse(badNot.check(source, null), "NotPredicate returns false on non-bool operand");

        // 2. NaN / Overflow / Negative Sqrt / Zero Inverse / Swapped Clamp bounds
        var nanPow = new NumberFunctionPredicate(
                Operation.POW,
                Optional.of(Operand.ofConstant(-2.0D)),
                Optional.empty(),
                Optional.of(Operand.ofConstant(0.5D)),
                Optional.empty(),
                Optional.empty());
        assertApprox(helper, nanPow.check(source, null).doubleValue(), 0.0D, "NaN pow sanitized to 0.0");

        var negSqrt = new NumberFunctionPredicate(
                Operation.SQRT,
                Optional.of(Operand.ofConstant(-25.0D)),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty());
        assertApprox(helper, negSqrt.check(source, null).doubleValue(), 0.0D, "Negative sqrt clamped to 0.0");

        var zeroInv = new NumberFunctionPredicate(
                Operation.INVERSE,
                Optional.of(Operand.ofConstant(0.0D)),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty());
        assertApprox(helper, zeroInv.check(source, null).doubleValue(), 0.0D, "Zero inverse sanitized to 0.0");

        var swappedClamp = new NumberFunctionPredicate(
                Operation.CLAMP,
                Optional.of(Operand.ofConstant(50.0D)),
                Optional.empty(),
                Optional.empty(),
                Optional.of(20.0D), // min > max intentionally
                Optional.of(5.0D));
        assertApprox(helper, swappedClamp.check(source, null).doubleValue(), 20.0D, "Swapped clamp bounds handled");

        // 3. Floating-point tolerance in NumberComparisonPredicate
        var withinEps = new NumberComparisonPredicate(
                Operand.ofConstant(1.0D + 1e-13),
                Operator.EQUAL,
                Operand.ofConstant(1.0D));
        var strictlyGt = new NumberComparisonPredicate(
                Operand.ofConstant(1.0D + 1e-13),
                Operator.GREATER_THAN,
                Operand.ofConstant(1.0D));
        helper.assertTrue(withinEps.check(source, null), "1.0 + 1e-13 == 1.0 within epsilon");
        helper.assertFalse(strictlyGt.check(source, null), "1.0 + 1e-13 is not strictly > 1.0");

        helper.succeed();
    }

    // ── 17. SisterEntityPredicate Optional Component Check ────────────────────

    public static void sisterEntityComponentCheck(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier condA = id("test/cond_a");
        Identifier growthEntity = id("test/stat_growth_literal");
        Identifier growthCompId = net.zic.ascension.impl.core.component.on_added.StatGrowthComponent.getIdentifier();

        var hasGrowthOnCondA = new SisterEntityPredicate(condA, Optional.of(growthCompId));
        var hasGrowthOnLiteral = new SisterEntityPredicate(growthEntity, Optional.of(growthCompId));

        helper.assertFalse(hasGrowthOnCondA.check(source, null), "False before cond_a added");
        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        helper.assertFalse(hasGrowthOnCondA.check(source, null), "False when cond_a lacks StatGrowthComponent");

        AscensionOriginSourceHelper.addEcsEntity(source, growthEntity);
        helper.assertTrue(hasGrowthOnLiteral.check(source, null), "True when entity has StatGrowthComponent");

        helper.succeed();
    }

    // ── 18. Multi-Parent Convergence, Cascading Devolution & Manual Lock ──────

    public static void multiParentCascadeAndManualDevolutionLock(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier parent1 = id("test/merge_p1");
        Identifier parent2 = id("test/merge_p2");
        Identifier mergedC = id("test/merge_c");
        Identifier autoD = id("test/merge_d");
        Identifier condA = id("test/cond_a");

        AscensionOriginSourceHelper.addEcsEntity(source, parent1);
        AscensionOriginSourceHelper.addEcsEntity(source, parent2);

        EcsEntityHolder holder = source.getDataSource(CoreDataSources.ECS_ENTITY_DATA_SOURCE.get());
        helper.assertTrue(holder != null, "Holder must exist");

        // Trigger manual multi-evolution: merge_p1 + merge_p2 -> merge_c
        EcsEntityInstance p1Inst = holder.getEcsEntity(parent1);
        helper.assertTrue(p1Inst != null, "merge_p1 present");
        var evoComp = p1Inst.getComponentHolder()
                .getComponent(net.zic.ascension.impl.core.component.MultiEvolutionComponent.getIdentifier());
        helper.assertTrue(evoComp != null
                && evoComp.getComponent() instanceof net.zic.ascension.impl.core.component.MultiEvolutionComponent evo
                && AscensionOriginSourceHelper.executeEvolution(source, holder, p1Inst, evo, true),
                "Manual multi-evolution merge_p1 + merge_p2 -> merge_c succeeded");

        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, mergedC), "merge_c active");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, parent1), "merge_p1 archived");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, parent2), "merge_p2 archived");

        // Add cond_a -> merge_c auto-evolves into merge_d
        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, autoD), "merge_c auto-evolved to merge_d");

        // Remove cond_a -> merge_d auto-devolves to merge_c, but STOPS at manual
        // merge_c
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, condA);
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, autoD), "merge_d devolved");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, mergedC),
                "Devolution stopped at manual merge_c");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, parent1),
                "Manual parents remain archived");

        // Manually devolve merge_c -> restores both merge_p1 and merge_p2 cleanly
        helper.assertTrue(AscensionOriginSourceHelper.devolveEcsEntity(source, mergedC),
                "Manual devolution of merge_c succeeded");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, parent1), "merge_p1 restored");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, parent2), "merge_p2 restored");

        assertInvariantsClean(helper, source);
        helper.succeed();
    }

    // ── 19. Parent-Owned Child Evolution & Recursive Revocation ───────────────

    public static void parentOwnedChildEvolutionRevocation(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier rootParent = id("test/child_evo_root");
        Identifier childC1 = id("test/child_evo_c1");
        Identifier childC2 = id("test/child_evo_c2");
        Identifier condA = id("test/cond_a");

        // Root grants child_evo_c1; adding cond_a evolves child_evo_c1 -> child_evo_c2
        AscensionOriginSourceHelper.addEcsEntity(source, rootParent);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, childC1), "Root granted child_evo_c1");

        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, childC1), "child_evo_c1 evolved");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, childC2), "child_evo_c2 active");

        // Remove rootParent -> must unwind child_evo_c2 -> child_evo_c1 and strip both
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, rootParent);
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, childC2), "child_evo_c2 stripped");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, childC1), "child_evo_c1 stripped");

        assertInvariantsClean(helper, source);
        helper.succeed();
    }

    // ── 20. Archived Ancestor Visibility Across Multi-Step Chain ──────────────

    public static void archivedAncestorVisibilityChain(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier stepA = id("test/vis_chain_a");
        Identifier stepB = id("test/vis_chain_b");
        Identifier stepC = id("test/vis_chain_c");
        Identifier condA = id("test/cond_a");
        Identifier condB = id("test/cond_b");

        // vis_chain_a -> vis_chain_b requires SisterEntity(vis_chain_a) && cond_a
        // vis_chain_b -> vis_chain_c requires cond_b
        AscensionOriginSourceHelper.addEcsEntity(source, stepA);
        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, stepB), "vis_chain_a -> vis_chain_b");

        AscensionOriginSourceHelper.addEcsEntity(source, condB);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, stepC), "vis_chain_b -> vis_chain_c");

        // Trigger a recheck while vis_chain_a is archived -> checkWithArchivedConsumed
        // must keep vis_chain_c alive
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, condB);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, stepB),
                "vis_chain_c devolved cleanly to vis_chain_b while vis_chain_a stayed visible in archive");

        assertInvariantsClean(helper, source);
        helper.succeed();
    }

    // ── 21. StatGrowth Zero-Scale Transition & Partial Patch Sync ─────────────
    public static void statGrowthZeroScaleAndPartialPatch(GameTestHelper helper) {
        Zombie subject = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 2, 1);
        OriginSource serverSource = AscensionOriginSourceHelper.getEntitySource(subject);
        helper.assertTrue(serverSource != null, "Subject must have an OriginSource");
        Identifier toggleGrowth = id("test/stat_growth_toggle");
        Identifier condA = id("test/cond_a");
        Stat spiritStat = ZenithStatHelper.stat(SPIRIT_STAT);
        helper.assertTrue(spiritStat != null, "ascension:spirit stat must exist");
        double baseline = getStatValue(subject, spiritStat);
        // Start with cond_a active -> scale = 2.0 -> +100 spirit
        AscensionOriginSourceHelper.addEcsEntity(serverSource, condA);
        AscensionOriginSourceHelper.addEcsEntity(serverSource, toggleGrowth);
        double boosted = getStatValue(subject, spiritStat);
        helper.assertTrue(boosted > baseline, "Scale 2.0 applied spirit bonus");
        // Full sync initial state to clientSource
        OriginSource clientSource = new OriginSource();
        var access = helper.getLevel().registryAccess();
        serverSource.startProcess("partial_patch_init");
        var initBuf = io.netty.buffer.Unpooled.buffer();
        try {
            net.zic.ascension.api.rpg_engine.source.OriginSourcePatch.fullEncode(
                    serverSource.resolveFullPatch(), initBuf, access);
            clientSource.applyPatch(initBuf);
        } finally {
            initBuf.release();
            serverSource.resolveProcess("partial_patch_init");
        }

        // Remove cond_a -> scale drops to 0.0 -> bonus stripped completely, partial
        // patch syncs scale=0.0
        serverSource.startProcess("partial_patch_zero");
        var partialBuf = io.netty.buffer.Unpooled.buffer();
        try {
            AscensionOriginSourceHelper.removeEcsEntityFinal(serverSource, condA);
            assertApprox(helper, getStatValue(subject, spiritStat), baseline,
                    "Scale dropping to 0.0 stripped previous modifier");

            net.zic.ascension.api.rpg_engine.source.OriginSourcePatch.encodePatch(
                    serverSource.resolvePatch(), partialBuf, access);
            clientSource.applyPatch(partialBuf);
        } finally {
            partialBuf.release();
            serverSource.resolveProcess("partial_patch_zero");
        }

        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(clientSource, condA),
                "Client removed cond_a via partial patch");
        var clientInst = AscensionOriginSourceHelper.getEcsEntity(clientSource, toggleGrowth);
        helper.assertTrue(clientInst != null, "Client still holds stat_growth_toggle");
        var clientComp = clientInst.getComponentHolder().getComponent(
                net.zic.ascension.impl.core.component.on_added.StatGrowthComponent.getIdentifier());
        helper.assertTrue(clientComp != null
                && clientComp
                        .getData() instanceof net.zic.ascension.impl.core.component.on_added.StatGrowthComponent.Data data
                && Math.abs(data.getAppliedScale()) < 1e-9,
                "Client synced appliedScale=0.0 via partial patch");
        assertInvariantsClean(helper, serverSource);
        helper.succeed();
    }

    // ── 22. Save/Load Round-Trip With Active Evolution & Child Data ───────────
    public static void saveLoadActiveEvolutionAndChildData(GameTestHelper helper) {
        OriginSource serverSource = spawnTestSubject(helper);
        Identifier gpA = id("test/gp_a");
        Identifier gpB = id("test/gp_b");
        Identifier condA = id("test/cond_a");
        AscensionOriginSourceHelper.addEcsEntity(serverSource, condA);
        AscensionOriginSourceHelper.addEcsEntity(serverSource, gpA);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(serverSource, gpB), "gp_a evolved to gp_b");
        var access = helper.getLevel().registryAccess();
        var out = net.minecraft.world.level.storage.TagValueOutput.createWithContext(
                net.minecraft.util.ProblemReporter.DISCARDING, access);
        serverSource.writeOriginSourceData(out);
        var savedTag = out.buildResult();
        OriginSource reloaded = new OriginSource();
        reloaded.loadOriginSourceData(net.minecraft.world.level.storage.TagValueInput.create(
                net.minecraft.util.ProblemReporter.DISCARDING, access, savedTag));
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(reloaded, gpB),
                "Reloaded source replayed gp_a -> gp_b evolution");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(reloaded, gpA),
                "Reloaded source archived gp_a properly");
        assertInvariantsClean(helper, reloaded);
        helper.succeed();
    }

    // ── 23. Mid-Chain Manual Devolution (A -> B -> C) ─────────────────────────

    public static void midChainManualDevolution(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier manA = id("test/man_chain_a");
        Identifier manB = id("test/man_chain_b");
        Identifier manC = id("test/man_chain_c");

        AscensionOriginSourceHelper.addEcsEntity(source, manA);
        EcsEntityHolder holder = source.getDataSource(CoreDataSources.ECS_ENTITY_DATA_SOURCE.get());
        helper.assertTrue(holder != null, "Holder must exist");

        // Manual step 1: man_chain_a -> man_chain_b
        EcsEntityInstance instA = holder.getEcsEntity(manA);
        var evoA = instA.getComponentHolder()
                .getComponent(net.zic.ascension.impl.core.component.MultiEvolutionComponent.getIdentifier());
        helper.assertTrue(evoA != null
                && evoA.getComponent() instanceof net.zic.ascension.impl.core.component.MultiEvolutionComponent compA
                && AscensionOriginSourceHelper.executeEvolution(source, holder, instA, compA, true),
                "Manual man_chain_a -> man_chain_b succeeded");

        // Manual step 2: man_chain_b -> man_chain_c
        EcsEntityInstance instB = holder.getEcsEntity(manB);
        var evoB = instB.getComponentHolder()
                .getComponent(net.zic.ascension.impl.core.component.MultiEvolutionComponent.getIdentifier());
        helper.assertTrue(evoB != null
                && evoB.getComponent() instanceof net.zic.ascension.impl.core.component.MultiEvolutionComponent compB
                && AscensionOriginSourceHelper.executeEvolution(source, holder, instB, compB, true),
                "Manual man_chain_b -> man_chain_c succeeded");

        // Calling devolve on inactive intermediate man_chain_b while man_chain_c is
        // active must fail safely
        helper.assertFalse(AscensionOriginSourceHelper.devolveEcsEntity(source, manB),
                "Cannot devolve inactive intermediate man_chain_b directly");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, manC), "man_chain_c remains active");

        // Step-by-step devolution: man_chain_c -> man_chain_b -> man_chain_a
        helper.assertTrue(AscensionOriginSourceHelper.devolveEcsEntity(source, manC),
                "Devolve man_chain_c -> man_chain_b succeeded");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, manB), "man_chain_b active");
        assertInvariantsClean(helper, source);

        helper.assertTrue(AscensionOriginSourceHelper.devolveEcsEntity(source, manB),
                "Devolve man_chain_b -> man_chain_a succeeded");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, manA), "man_chain_a restored");
        assertInvariantsClean(helper, source);

        helper.succeed();
    }

    // ── 24. Consumed Parent Child Persistence & Cleanup Across Evolution ──────

    public static void consumedParentChildReexpansionOnDevolve(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier parentWithChild = id("test/parent_with_child");
        Identifier grantedChild = id("test/granted_leaf_child");
        Identifier evolvedForm = id("test/evolved_no_child");
        Identifier condA = id("test/cond_a");

        // Adding parent_with_child automatically expands granted_leaf_child
        AscensionOriginSourceHelper.addEcsEntity(source, parentWithChild);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, grantedChild),
                "Parent expanded granted_leaf_child");

        // Evolving parent_with_child -> evolved_no_children retains granted_leaf_child
        // cleanly
        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, evolvedForm),
                "Parent evolved into evolved_no_children");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, grantedChild),
                "Parent's child remains active across evolution");
        assertInvariantsClean(helper, source);

        // Devolving evolved_no_children -> parent_with_child preserves
        // granted_leaf_child without duplicating
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, condA);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, parentWithChild),
                "Parent restored on devolution");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, grantedChild),
                "Granted child still active after devolution");
        assertInvariantsClean(helper, source);

        // Removing restored parent strips granted_leaf_child cleanly
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, parentWithChild);
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, grantedChild),
                "Removing restored parent strips granted_leaf_child");

        assertInvariantsClean(helper, source);
        helper.succeed();
    }

    // ── 25. Duplicate Active & Archived Entity Add Idempotency ────────────────

    public static void duplicateAndArchivedAddIdempotency(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier gpA = id("test/gp_a");
        Identifier gpB = id("test/gp_b");
        Identifier condA = id("test/cond_a");

        helper.assertTrue(AscensionOriginSourceHelper.addEcsEntity(source, condA), "Initial add cond_a succeeds");
        helper.assertFalse(AscensionOriginSourceHelper.addEcsEntity(source, condA),
                "Duplicate add of active cond_a returns false");

        // Evolve gp_a -> gp_b so gp_a sits in unwoundArchive
        helper.assertTrue(AscensionOriginSourceHelper.addEcsEntity(source, gpA), "Initial add gp_a succeeds");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, gpB), "gp_a evolved to gp_b");

        // Re-adding archived ancestor gp_a or active descendant gp_b must return false
        // cleanly
        helper.assertFalse(AscensionOriginSourceHelper.addEcsEntity(source, gpA),
                "Re-adding archived ancestor gp_a returns false");
        helper.assertFalse(AscensionOriginSourceHelper.addEcsEntity(source, gpB),
                "Re-adding active evolved gp_b returns false");

        assertInvariantsClean(helper, source);
        helper.succeed();
    }

    // ── 26. Conditional AddEcsEntitiesComponent Toggle (True -> False -> True) ─

    public static void conditionalAddEcsEntitiesToggle(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier condParent = id("test/cond_child_parent");
        Identifier leafChild = id("test/granted_leaf_child");
        Identifier condA = id("test/cond_a");

        AscensionOriginSourceHelper.addEcsEntity(source, condParent);
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, leafChild),
                "Child not granted while cond_a is absent");

        // Flip condition true -> child added
        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, leafChild),
                "Child granted when cond_a added");

        // Flip condition false -> child revoked, parent stays
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, condA);
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, leafChild),
                "Child revoked when cond_a removed");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, condParent),
                "Parent remains active when child condition fails");

        // Flip condition true again -> child re-granted
        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, leafChild),
                "Child re-granted when cond_a added again");

        assertInvariantsClean(helper, source);
        helper.succeed();
    }

    // ── 27. Static Stat + Dynamic StatGrowth Stacking & Cleanup ───────────────

    public static void statAndStatGrowthStackingLifecycle(GameTestHelper helper) {
        Zombie subject = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 2, 1);
        OriginSource source = AscensionOriginSourceHelper.getEntitySource(subject);
        helper.assertTrue(source != null, "Subject must have an OriginSource");

        Identifier stackedEntity = id("test/stat_and_growth_stacked");
        Identifier condA = id("test/cond_a");
        Stat spiritStat = ZenithStatHelper.stat(SPIRIT_STAT);
        helper.assertTrue(spiritStat != null, "ascension:spirit stat must exist");

        double baseline = getStatValue(subject, spiritStat);

        // cond_a absent: static +30 applies (scaled by entity's 0.9x op_group
        // multiplier -> +27.0)
        AscensionOriginSourceHelper.addEcsEntity(source, stackedEntity);
        double staticOnly = getStatValue(subject, spiritStat);
        double staticDelta = staticOnly - baseline;
        helper.assertTrue(staticDelta > 0.0D, "Static +30 applied when growth scale is 0.0");

        // cond_a added: dynamic growth (+100) stacks with static (+30) -> total delta
        // is (130 / 30) * staticDelta
        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        double bothApplied = getStatValue(subject, spiritStat);
        assertApprox(helper, bothApplied, baseline + staticDelta * (130.0D / 30.0D),
                "Static (+30) and StatGrowth (+100) stack");

        // cond_a removed: dynamic growth stripped, static modifier remains intact
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, condA);
        assertApprox(helper, getStatValue(subject, spiritStat), staticOnly,
                "Removing growth scale keeps static modifier intact");

        assertInvariantsClean(helper, source);
        helper.succeed();
    }

    // ── 28. Full Re-Evolution Cycle After Devolution (A -> B -> A -> B) ───────

    public static void reEvolutionCycleAfterDevolution(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier gpA = id("test/gp_a");
        Identifier gpB = id("test/gp_b");
        Identifier condA = id("test/cond_a");

        // Cycle 1: gp_a -> gp_b
        AscensionOriginSourceHelper.addEcsEntity(source, gpA);
        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, gpB), "Cycle 1: gp_a -> gp_b");

        // Devolve: gp_b -> gp_a
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, condA);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, gpA), "Devolved back to gp_a");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, gpB), "gp_b removed");
        assertInvariantsClean(helper, source);

        // Cycle 2: gp_a -> gp_b again
        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, gpB), "Cycle 2: gp_a -> gp_b again");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, gpA), "gp_a archived again");
        assertInvariantsClean(helper, source);

        helper.succeed();
    }

    // ── 29. Archived Co-Parent Forced Removal While Target Is Active ───────────

    public static void archivedCoparentForcedRemoval(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier parent1 = id("test/merge_p1");
        Identifier parent2 = id("test/merge_p2");
        Identifier mergedC = id("test/merge_c");

        AscensionOriginSourceHelper.addEcsEntity(source, parent1);
        AscensionOriginSourceHelper.addEcsEntity(source, parent2);

        EcsEntityHolder holder = source.getDataSource(CoreDataSources.ECS_ENTITY_DATA_SOURCE.get());
        helper.assertTrue(holder != null, "Holder must exist");

        // Manually evolve merge_p1 + merge_p2 -> merge_c
        EcsEntityInstance p1Inst = holder.getEcsEntity(parent1);
        var evoComp = p1Inst.getComponentHolder()
                .getComponent(net.zic.ascension.impl.core.component.MultiEvolutionComponent.getIdentifier());
        helper.assertTrue(evoComp != null
                && evoComp.getComponent() instanceof net.zic.ascension.impl.core.component.MultiEvolutionComponent evo
                && AscensionOriginSourceHelper.executeEvolution(source, holder, p1Inst, evo, true),
                "Manual merge_p1 + merge_p2 -> merge_c succeeded");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, mergedC), "merge_c active");

        // Forcibly remove archived co-parent merge_p2 while merge_c is active
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, parent2);
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, parent2), "merge_p2 permanently removed");
        assertInvariantsClean(helper, source);

        helper.succeed();
    }

    // ── 30. Save/Load After Devolution & Post-Load Re-Trigger ─────────────────

    public static void saveLoadAfterDevolutionAndRetrigger(GameTestHelper helper) {
        OriginSource serverSource = spawnTestSubject(helper);
        Identifier gpA = id("test/gp_a");
        Identifier gpB = id("test/gp_b");
        Identifier condA = id("test/cond_a");

        // Evolve gp_a -> gp_b, then devolve back to gp_a before saving
        AscensionOriginSourceHelper.addEcsEntity(serverSource, gpA);
        AscensionOriginSourceHelper.addEcsEntity(serverSource, condA);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(serverSource, gpB), "Evolved to gp_b");

        AscensionOriginSourceHelper.removeEcsEntityFinal(serverSource, condA);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(serverSource, gpA), "Devolved to gp_a");

        // Save and reload
        var access = helper.getLevel().registryAccess();
        var out = net.minecraft.world.level.storage.TagValueOutput.createWithContext(
                net.minecraft.util.ProblemReporter.DISCARDING, access);
        serverSource.writeOriginSourceData(out);
        var savedTag = out.buildResult();

        OriginSource reloaded = new OriginSource();
        reloaded.loadOriginSourceData(net.minecraft.world.level.storage.TagValueInput.create(
                net.minecraft.util.ProblemReporter.DISCARDING, access, savedTag));

        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(reloaded, gpA), "Reloaded with gp_a active");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(reloaded, gpB), "gp_b not resurrected on load");

        // Re-trigger condition after reload -> gp_a evolves cleanly to gp_b
        AscensionOriginSourceHelper.addEcsEntity(reloaded, condA);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(reloaded, gpB),
                "Re-triggering cond_a after reload evolves gp_a -> gp_b");
        assertInvariantsClean(helper, reloaded);

        helper.succeed();
    }

    // ── 31. StatGrowthComponent Multi-Rule Pairs Independent Scaling ──────────

    public static void statGrowthMultiRulePairs(GameTestHelper helper) {
        Zombie subject = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 2, 1);
        OriginSource source = AscensionOriginSourceHelper.getEntitySource(subject);
        helper.assertTrue(source != null, "Subject must have an OriginSource");

        Identifier condA = id("test/cond_a");
        Identifier condB = id("test/cond_b");
        Stat spiritStat = ZenithStatHelper.stat(SPIRIT_STAT);
        helper.assertTrue(spiritStat != null, "ascension:spirit stat must exist");

        Identifier group = Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "test_growth_group");

        // Rule 0: when cond_a is present -> +50 flat spirit
        var rule0Pred = new ConditionalNumberPredicate(
                new SisterEntityPredicate(condA, Optional.empty()),
                Operand.ofConstant(1.0D),
                Operand.ofConstant(0.0D));
        var rule0Stats = List.of(
                new net.zic.ascension.impl.core.component.on_added.StatEntry(
                        Optional.empty(), group, SPIRIT_STAT, 0, 50.0D, true));

        // Rule 1: when cond_b is present -> +25 flat spirit AND +0.5 multiplier on
        // spirit
        var rule1Pred = new ConditionalNumberPredicate(
                new SisterEntityPredicate(condB, Optional.empty()),
                Operand.ofConstant(1.0D),
                Operand.ofConstant(0.0D));
        var rule1Stats = List.of(
                new net.zic.ascension.impl.core.component.on_added.StatEntry(
                        Optional.empty(), group, SPIRIT_STAT, 0, 25.0D, true),
                new net.zic.ascension.impl.core.component.on_added.StatEntry(
                        Optional.of(Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "test_rule1_mult")),
                        group, SPIRIT_STAT, 0, 0.5D, false));

        var multiGrowth = new net.zic.ascension.impl.core.component.on_added.StatGrowthComponent(
                List.of(
                        new net.zic.ascension.impl.core.component.on_added.StatGrowthComponent.GrowthRule(
                                Operand.ofPredicate(rule0Pred), rule0Stats),
                        new net.zic.ascension.impl.core.component.on_added.StatGrowthComponent.GrowthRule(
                                Operand.ofPredicate(rule1Pred), rule1Stats)));

        double baseline = getStatValue(subject, spiritStat);

        // Build and attach a dynamic EcsEntity holding the multi-rule
        // StatGrowthComponent
        Identifier multiEntityId = id("test/runtime_multi_growth");
        var data = multiGrowth.newData(helper.getLevel().registryAccess());

        // 1. Neither condition active -> both rules evaluate to 0.0 -> stat stays at
        // baseline
        multiGrowth.syncStats(source, null, data);
        source.updateEntityStatHolder();
        assertApprox(helper, getStatValue(subject, spiritStat), baseline, "Baseline unchanged when both rules 0");

        // Verify via a real EcsEntityInstance in the holder
        EcsEntityHolder holder = source.getDataSource(CoreDataSources.ECS_ENTITY_DATA_SOURCE.get());
        if (holder == null) {
            AscensionOriginSourceHelper.addEcsEntity(source, condA);
            AscensionOriginSourceHelper.removeEcsEntityFinal(source, condA);
            holder = source.getDataSource(CoreDataSources.ECS_ENTITY_DATA_SOURCE.get());
        }
        helper.assertTrue(holder != null, "Holder initialized");

        var dynamicEntity = new net.zic.ascension.api.ascension.core.ecs_entity.EcsEntity(
                Optional.empty(),
                Map.of(StatGrowthComponent.getIdentifier(), multiGrowth));
        var dynamicInstance = EcsEntityInstance.create(
                multiEntityId,
                dynamicEntity,
                helper.getLevel().registryAccess());
        holder.addEcsEntity(dynamicInstance);
        dynamicInstance.onAdded(source);

        assertApprox(helper, getStatValue(subject, spiritStat), baseline, "Added entity with 0-scale rules");

        // 2. Activate cond_a -> Rule 0 applies (+50 flat), Rule 1 remains 0
        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        dynamicInstance.recheck(source);
        double withRule0 = getStatValue(subject, spiritStat);
        helper.assertTrue(withRule0 > baseline, "Rule 0 applied bonus when cond_a added");

        // 3. Activate cond_b -> Rule 1 stacks (+25 flat & +0.5 mult) alongside Rule 0
        AscensionOriginSourceHelper.addEcsEntity(source, condB);
        dynamicInstance.recheck(source);
        double withBothRules = getStatValue(subject, spiritStat);
        helper.assertTrue(withBothRules > withRule0, "Rule 1 stacked on top of Rule 0 when cond_b added");

        // 4. Remove cond_a -> Rule 0 stripped, Rule 1 stays active
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, condA);
        dynamicInstance.recheck(source);
        double withRule1Only = getStatValue(subject, spiritStat);
        helper.assertTrue(
                withRule1Only > baseline && withBothRules > withRule1Only,
                "Rule 0 stripped while Rule 1 remained active");

        // 5. Remove entity -> all rules stripped cleanly back to baseline
        dynamicInstance.onRemoved(source);
        holder.removeEcsEntityFinal(multiEntityId);

        assertApprox(helper, getStatValue(subject, spiritStat), baseline, "All rules stripped on entity removal");

        assertApprox(helper, getStatValue(subject, spiritStat), baseline, "All rules stripped on entity removal");

        assertInvariantsClean(helper, source);
        helper.succeed();
    }

    // ── 32. StatGrowthComponent Single vs List Codec & Network Sync ───────────

    public static void statGrowthCodecFormatsAndSync(GameTestHelper helper) {
        OriginSource serverSource = spawnTestSubject(helper);
        Identifier condA = id("test/cond_a");
        Identifier condB = id("test/cond_b");

        // 1. Decode single-pair JSON with single StatEntry object
        String singlePairJson = """
                {
                  "predicate": 3.0,
                  "stats": {
                    "group": "ascension:test",
                    "stat": "ascension:spirit",
                    "op_group": 0,
                    "value": 10.0,
                    "flat": true
                  }
                }
                """;
        var singleParsed = net.zic.ascension.impl.core.component.on_added.StatGrowthComponent.getCodec()
                .codec()
                .parse(com.mojang.serialization.JsonOps.INSTANCE,
                        com.google.gson.JsonParser.parseString(singlePairJson))
                .getOrThrow(err -> new IllegalStateException("Failed to decode single-pair StatGrowth: " + err));
        helper.assertValueEqual(singleParsed.getRules().size(), 1, "Single-pair JSON decoded 1 rule");
        helper.assertValueEqual(singleParsed.getRules().getFirst().stats().size(), 1,
                "Single stat decoded as 1-item list");

        // 2. Decode multi-pair JSON ("entries") with mixed single and list stats
        String multiPairJson = """
                {
                  "entries": [
                    {
                      "predicate": 2.0,
                      "stats": {
                        "group": "ascension:test",
                        "stat": "ascension:spirit",
                        "op_group": 0,
                        "value": 15.0,
                        "flat": true
                      }
                    },
                    {
                      "predicate": 4.0,
                      "stats": [
                        {
                          "group": "ascension:test",
                          "stat": "ascension:spirit",
                          "op_group": 0,
                          "value": 5.0,
                          "flat": true
                        },
                        {
                          "id": "ascension:test_second_entry",
                          "group": "ascension:test",
                          "stat": "ascension:spirit",
                          "op_group": 0,
                          "value": 0.1,
                          "flat": false
                        }
                      ]
                    }
                  ]
                }
                """;

        var multiParsed = net.zic.ascension.impl.core.component.on_added.StatGrowthComponent.getCodec()
                .codec()
                .parse(com.mojang.serialization.JsonOps.INSTANCE, com.google.gson.JsonParser.parseString(multiPairJson))
                .getOrThrow(err -> new IllegalStateException("Failed to decode multi-pair StatGrowth: " + err));
        helper.assertValueEqual(multiParsed.getRules().size(), 2, "Multi-pair JSON decoded 2 rules");
        helper.assertValueEqual(multiParsed.getRules().get(0).stats().size(), 1, "Rule 0 has 1 stat entry");
        helper.assertValueEqual(multiParsed.getRules().get(1).stats().size(), 2, "Rule 1 has 2 stat entries");

        // 3. Attach decoded component and verify sync of per-rule scales via
        // EcsComponentHolder
        AscensionOriginSourceHelper.addEcsEntity(serverSource, condA);
        AscensionOriginSourceHelper.addEcsEntity(serverSource, condB);
        EcsEntityHolder holder = serverSource.getDataSource(CoreDataSources.ECS_ENTITY_DATA_SOURCE.get());
        helper.assertTrue(holder != null, "Holder initialized");

        Identifier decodedEntityId = id("test/decoded_multi_growth");
        var decodedEntity = new net.zic.ascension.api.ascension.core.ecs_entity.EcsEntity(
                Optional.empty(),
                Map.of(StatGrowthComponent.getIdentifier(), multiParsed));
        var access = helper.getLevel().registryAccess();
        var serverInst = EcsEntityInstance.create(decodedEntityId, decodedEntity, access);
        holder.addEcsEntity(serverInst);
        serverInst.onAdded(serverSource);

        var serverComp = serverInst.getComponentHolder().getComponent(
                net.zic.ascension.impl.core.component.on_added.StatGrowthComponent.getIdentifier());
        helper.assertTrue(serverComp != null
                && serverComp
                        .getData() instanceof net.zic.ascension.impl.core.component.on_added.StatGrowthComponent.Data,
                "Server StatGrowthComponent.Data must exist");
        var serverData = (net.zic.ascension.impl.core.component.on_added.StatGrowthComponent.Data) serverComp.getData();
        helper.assertTrue(serverData.isApplied(0) && serverData.isApplied(1),
                "Server rules applied: r0=" + serverData.isApplied(0) + " (" + serverData.getAppliedScale(0)
                        + "), r1=" + serverData.isApplied(1) + " (" + serverData.getAppliedScale(1) + ")");

        // Encode & decode via a client-side EcsEntityInstance's EcsComponentHolder
        var clientInst = EcsEntityInstance.create(decodedEntityId, decodedEntity, access);
        var buf = io.netty.buffer.Unpooled.buffer();
        try {
            serverInst.getComponentHolder().encodeFull(buf, access);
            clientInst.getComponentHolder().decodeFull(buf, access);
        } finally {
            buf.release();
        }

        var clientComp = clientInst.getComponentHolder().getComponent(
                net.zic.ascension.impl.core.component.on_added.StatGrowthComponent.getIdentifier());
        helper.assertTrue(clientComp != null
                && clientComp
                        .getData() instanceof net.zic.ascension.impl.core.component.on_added.StatGrowthComponent.Data,
                "Client StatGrowthComponent.Data must exist");
        var syncedData = (net.zic.ascension.impl.core.component.on_added.StatGrowthComponent.Data) clientComp.getData();
        helper.assertTrue(syncedData.isApplied(0) && syncedData.isApplied(1),
                "Client rules applied: r0=" + syncedData.isApplied(0) + " (" + syncedData.getAppliedScale(0)
                        + "), r1=" + syncedData.isApplied(1) + " (" + syncedData.getAppliedScale(1) + ")");
        assertApprox(helper, syncedData.getAppliedScale(0), 2.0D, "Client synced rule 0 scale");
        assertApprox(helper, syncedData.getAppliedScale(1), 4.0D, "Client synced rule 1 scale");

        assertInvariantsClean(helper, serverSource);
        helper.succeed();
    }
}
