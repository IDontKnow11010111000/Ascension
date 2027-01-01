package net.zic.ascension.gametest;

import net.zic.zenithlib.common.ZenithAttachments;
import net.zic.zenithlib.stats.Stat;
import net.zic.zenithlib.stats.ZenithStatHelper;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.zic.ascension.api.ascension.core.component.EcsComponentInstance;
import net.zic.ascension.api.ascension.core.component.EcsComponent;
import net.zic.ascension.api.rpg_engine.source.OriginSourcePatch;
import net.zic.ascension.impl.core.component.AddEcsEntitiesComponent;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.CoreDataSources;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityHolder;
import net.zic.ascension.api.ascension.core.source.AscensionOriginSourceHelper;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntity;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.impl.core.component.AddEcsEntitiesComponent;
import net.zic.ascension.impl.core.component.MultiEvolutionComponent;
import net.zic.ascension.impl.core.component.RequirementComponent;
import net.zic.ascension.impl.core.predicate.SisterEntityPredicate;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

@EventBusSubscriber(modid = AscensionCraft.MOD_ID)
public final class EcsEvolutionGameTests {

    private static Identifier SPIRIT_STAT = Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "spirit");
    private static final Identifier EMPTY_STRUCTURE = Identifier.withDefaultNamespace("empty");

    public static final DeferredRegister<Consumer<GameTestHelper>> TEST_FUNCTIONS = DeferredRegister
            .create(Registries.TEST_FUNCTION, AscensionCraft.MOD_ID);

    static {
        TEST_FUNCTIONS.register("multi_parent_evolution",
                () -> EcsEvolutionGameTests::multiParentEvolutionAndIndexAliasing);
        TEST_FUNCTIONS.register("chained_auto_evolution", () -> EcsEvolutionGameTests::chainedAutoEvolution);
        TEST_FUNCTIONS.register("manual_boundary_devolution",
                () -> EcsEvolutionGameTests::manualBoundaryStopsAutoDevolution);
        TEST_FUNCTIONS.register("revoke_evolved_child",
                () -> EcsEvolutionGameTests::revokingEvolvedChildPreservesCoParent);
        TEST_FUNCTIONS.register("devolve_parent_with_evolved_child",
                () -> EcsEvolutionGameTests::devolvingParentWithEvolvedChildPreservesCoParent);
        TEST_FUNCTIONS.register("save_load_round_trip", () -> EcsEvolutionGameTests::saveLoadRoundTrip);
        TEST_FUNCTIONS.register("diamond_convergence", () -> EcsEvolutionGameTests::diamondConvergence);
        TEST_FUNCTIONS.register("network_patch_sync", () -> EcsEvolutionGameTests::networkPatchSync);
        TEST_FUNCTIONS.register("diamond_inheritance", () -> EcsEvolutionGameTests::diamondInheritance);
        TEST_FUNCTIONS.register("verify_invariants_catches_corruption",
                () -> EcsEvolutionGameTests::verifyInvariantsCatchesCorruption);
        TEST_FUNCTIONS.register("chained_save_load_round_trip", () -> EcsEvolutionGameTests::chainedSaveLoadRoundTrip);
        TEST_FUNCTIONS.register("offline_auto_condition_invalidated",
                () -> EcsEvolutionGameTests::offlineAutoConditionInvalidated);
        TEST_FUNCTIONS.register("pre_event_cancellation_rollback",
                () -> EcsEvolutionGameTests::preEventCancellationRollback);
        TEST_FUNCTIONS.register("shared_child_ownership", () -> EcsEvolutionGameTests::sharedChildOwnership);
        TEST_FUNCTIONS.register("remove_evolved_target_purges_history",
                () -> EcsEvolutionGameTests::removeEvolvedTargetPurgesHistory);
        TEST_FUNCTIONS.register("duplicate_evolution_target_blocked",
                () -> EcsEvolutionGameTests::duplicateEvolutionTargetBlocked);
        TEST_FUNCTIONS.register("re_evolution_after_devolution",
                () -> EcsEvolutionGameTests::reEvolutionAfterDevolution);
        TEST_FUNCTIONS.register("duplicate_add_entries_or_semantics",
                () -> EcsEvolutionGameTests::duplicateAddEntriesOrSemantics);
        TEST_FUNCTIONS.register("failed_manual_evolution_no_side_effects",
                () -> EcsEvolutionGameTests::failedManualEvolutionNoSideEffects);
        TEST_FUNCTIONS.register("multi_tick_evolution_and_devolution",
                () -> EcsEvolutionGameTests::multiTickEvolutionAndDevolution);
        TEST_FUNCTIONS.register("requirement_suspend_and_unsuspend",
                () -> EcsEvolutionGameTests::requirementSuspendAndUnsuspend);
        TEST_FUNCTIONS.register("requirement_revokes_and_restores_children",
                () -> EcsEvolutionGameTests::requirementRevokesAndRestoresChildren);
        TEST_FUNCTIONS.register("requirement_devolves_auto_evolution_first",
                () -> EcsEvolutionGameTests::requirementDevolvesAutoEvolutionFirst);
        TEST_FUNCTIONS.register("requirement_respects_manual_evolution_wall",
                () -> EcsEvolutionGameTests::requirementRespectsManualEvolutionWall);
        TEST_FUNCTIONS.register("requirement_save_load_while_suspended",
                () -> EcsEvolutionGameTests::requirementSaveLoadWhileSuspended);
        TEST_FUNCTIONS.register("requirement_network_patch_sync",
                () -> EcsEvolutionGameTests::requirementNetworkPatchSync);
        TEST_FUNCTIONS.register("requirement_duplicate_add_while_suspended",
                () -> EcsEvolutionGameTests::requirementDuplicateAddWhileSuspended);
        TEST_FUNCTIONS.register("requirement_manual_devolution_with_false_req",
                () -> EcsEvolutionGameTests::requirementManualDevolutionWithFalseRequirement);
        TEST_FUNCTIONS.register("requirement_shared_child_reclaimed_by_coparent",
                () -> EcsEvolutionGameTests::requirementSharedChildReclaimedByActiveCoParent);
        TEST_FUNCTIONS.register("requirement_multi_parent_auto_evo_devolution",
                () -> EcsEvolutionGameTests::requirementMultiParentAutoEvolutionDevolution);
        TEST_FUNCTIONS.register("requirement_hard_remove_while_suspended",
                () -> EcsEvolutionGameTests::requirementHardRemoveWhileSuspended);
        TEST_FUNCTIONS.register("requirement_strips_and_restores_benefits",
                () -> EcsEvolutionGameTests::requirementStripsAndRestoresSkillsAndStats);
        TEST_FUNCTIONS.register("requirement_on_auto_added_child_no_loop",
                () -> EcsEvolutionGameTests::requirementOnAutoAddedChildNoLoop);
        TEST_FUNCTIONS.register("requirement_suspended_invisible_to_sister_pred",
                () -> EcsEvolutionGameTests::requirementSuspendedEntityInvisibleToSisterPredicate);
        TEST_FUNCTIONS.register("requirement_multi_step_chain_devolves_and_suspends",
                () -> EcsEvolutionGameTests::requirementMultiStepChainDevolvesAndSuspends);
        TEST_FUNCTIONS.register("requirement_pre_added_cancel_keeps_suspended",
                () -> EcsEvolutionGameTests::requirementPreAddedCancelKeepsEntitySuspended);
        TEST_FUNCTIONS.register("requirement_clear_for_load_cleans_suspended",
                () -> EcsEvolutionGameTests::requirementClearForLoadCleansSuspendedState);
        TEST_FUNCTIONS.register("requirement_reload_active_evo_ancestor_listener",
                () -> EcsEvolutionGameTests::requirementReloadActiveEvolutionAncestorListener);

    }

    @SubscribeEvent
    public static void onRegisterGameTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> env = event.registerEnvironment(testId("ecs_evolution_env"));

        registerFunctionTest(event, env, "multi_parent_evolution");
        registerFunctionTest(event, env, "chained_auto_evolution");
        registerFunctionTest(event, env, "manual_boundary_devolution");
        registerFunctionTest(event, env, "revoke_evolved_child");
        registerFunctionTest(event, env, "devolve_parent_with_evolved_child");
        registerFunctionTest(event, env, "save_load_round_trip");
        registerFunctionTest(event, env, "diamond_convergence");
        registerFunctionTest(event, env, "network_patch_sync");
        registerFunctionTest(event, env, "diamond_inheritance");
        registerFunctionTest(event, env, "verify_invariants_catches_corruption");
        registerFunctionTest(event, env, "chained_save_load_round_trip");
        registerFunctionTest(event, env, "offline_auto_condition_invalidated");
        registerFunctionTest(event, env, "pre_event_cancellation_rollback");
        registerFunctionTest(event, env, "shared_child_ownership");
        registerFunctionTest(event, env, "remove_evolved_target_purges_history");
        registerFunctionTest(event, env, "duplicate_evolution_target_blocked");
        registerFunctionTest(event, env, "re_evolution_after_devolution");
        registerFunctionTest(event, env, "duplicate_add_entries_or_semantics");
        registerFunctionTest(event, env, "failed_manual_evolution_no_side_effects");
        registerFunctionTest(event, env, "multi_tick_evolution_and_devolution");
        registerFunctionTest(event, env, "requirement_suspend_and_unsuspend");
        registerFunctionTest(event, env, "requirement_revokes_and_restores_children");
        registerFunctionTest(event, env, "requirement_devolves_auto_evolution_first");
        registerFunctionTest(event, env, "requirement_respects_manual_evolution_wall");
        registerFunctionTest(event, env, "requirement_save_load_while_suspended");
        registerFunctionTest(event, env, "requirement_network_patch_sync");
        registerFunctionTest(event, env, "requirement_duplicate_add_while_suspended");
        registerFunctionTest(event, env, "requirement_manual_devolution_with_false_req");
        registerFunctionTest(event, env, "requirement_shared_child_reclaimed_by_coparent");
        registerFunctionTest(event, env, "requirement_multi_parent_auto_evo_devolution");
        registerFunctionTest(event, env, "requirement_hard_remove_while_suspended");
        registerFunctionTest(event, env, "requirement_strips_and_restores_benefits");
        registerFunctionTest(event, env, "requirement_on_auto_added_child_no_loop");
        registerFunctionTest(event, env, "requirement_suspended_invisible_to_sister_pred");
        registerFunctionTest(event, env, "requirement_multi_step_chain_devolves_and_suspends");
        registerFunctionTest(event, env, "requirement_pre_added_cancel_keeps_suspended");
        registerFunctionTest(event, env, "requirement_clear_for_load_cleans_suspended");
        registerFunctionTest(event, env, "requirement_reload_active_evo_ancestor_listener");

    }

    private static double getStatValue(Zombie subject, Stat targetStat) {
        return subject.getData(ZenithAttachments.STAT_HOLDER)
                .getStat(targetStat);
    }

    private static void assertApprox(GameTestHelper helper, double actual, double expected, String label) {
        double diff = Math.abs(actual - expected);
        boolean ok = diff <= 1e-9 || diff <= 1e-7 * Math.max(Math.abs(actual), Math.abs(expected));
        helper.assertTrue(ok, label + ": expected " + expected + " but got " + actual);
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
                100, // maxTicks
                0, // setupTicks
                true // required
        );
        event.registerTest(testId, info -> new FunctionGameTestInstance(fnKey, info), data);
    }

    private static Identifier testId(String path) {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, path);
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "ecs_entities/" + path);
    }

    private static void assertInvariantsClean(GameTestHelper helper, OriginSource source) {
        assertInvariantsClean(helper, source, false);
    }

    private static void assertInvariantsClean(GameTestHelper helper, OriginSource source, boolean isClientSide) {
        EcsEntityHolder holder = getHolder(source);
        helper.assertTrue(holder != null, "OriginSource must have an EcsEntityHolder");
        java.util.List<String> errors = holder.verifyInvariants(isClientSide);
        helper.assertTrue(
                errors.isEmpty(),
                "Expected clean EcsEntityHolder invariants, but found: " + String.join("; ", errors));
    }

    private static OriginSource spawnTestSubject(GameTestHelper helper) {
        Zombie subject = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 2, 1);
        OriginSource source = AscensionOriginSourceHelper.getEntitySource(subject);
        helper.assertTrue(source != null, "Subject must have an OriginSource");
        return source;
    }

    private static EcsEntityHolder getHolder(OriginSource source) {
        return source.getDataSource(CoreDataSources.ECS_ENTITY_DATA_SOURCE.get());
    }

    // ──Test Cases──────────────────────────────────────────────────────────────

    public static void multiParentEvolutionAndIndexAliasing(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier a = id("test/evo_parent_a");
        Identifier b = id("test/evo_parent_b");
        Identifier c = id("test/evo_target_c");

        helper.assertTrue(AscensionOriginSourceHelper.addEcsEntity(source, a), "Should add A");
        Integer idxA = AscensionOriginSourceHelper.getInvarientIndex(source, a);
        helper.assertTrue(idxA != null, "A must have invariant index");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, a), "A should not evolve alone");

        helper.assertTrue(AscensionOriginSourceHelper.addEcsEntity(source, b), "Should add B");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, a), "A should be consumed");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, b), "B should be consumed");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, c), "C should be active");

        var resolvedFromA = AscensionOriginSourceHelper.getByInvarientIndex(source, idxA);
        helper.assertTrue(
                resolvedFromA != null && resolvedFromA.getEcsEntityId().equals(c),
                "A's invariant index must alias to C");

        assertInvariantsClean(helper, source);
        helper.succeed();
    }

    public static void chainedAutoEvolution(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier start = id("test/chain_a");
        Identifier end = id("test/chain_d");

        helper.assertTrue(AscensionOriginSourceHelper.addEcsEntity(source, start), "Should add chain_a");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, end), "Should auto-chain to chain_d");
        helper.assertValueEqual(getHolder(source).getEvolutionHistory().size(), 3, "Evolution history depth");

        helper.succeed();
    }

    public static void manualBoundaryStopsAutoDevolution(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier condZ = id("test/cond_z");
        Identifier condA = id("test/cond_a");
        Identifier condB = id("test/cond_b");
        Identifier z = id("test/ggp_z");
        Identifier a = id("test/ggp_a");
        Identifier b = id("test/ggp_b");
        Identifier c = id("test/ggp_c");

        AscensionOriginSourceHelper.addEcsEntity(source, condZ);
        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        AscensionOriginSourceHelper.addEcsEntity(source, condB);
        AscensionOriginSourceHelper.addEcsEntity(source, z);

        helper.assertTrue(AscensionOriginSourceHelper.triggerManualEvolution(source, z), "Manual Z -> A");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, c), "Auto A -> B -> C");

        // 1. Invalidate great-grandparent Z: manual boundary protects C
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, condZ);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, c), "C protected by manual Z -> A");

        // 2. Invalidate parent B: C -> B
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, condB);
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, c), "C -> B");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, b), "B active");

        // 3. Invalidate grandparent A: B -> A, stops at A
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, condA);
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, b), "B -> A");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, a), "Stopped at A");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, z), "Z not restored");

        helper.succeed();
    }

    /**
     * P -[adds if cond_p]-> C; C + S -[auto]-> E
     * Remove cond_p -> E devolves to C + S, C is removed, independent S survives.
     */
    public static void revokingEvolvedChildPreservesCoParent(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier condP = id("test/cond_p");
        Identifier parent = id("test/granter_p");
        Identifier child = id("test/granted_c");
        Identifier sibling = id("test/independent_s");
        Identifier evolved = id("test/merged_e");

        AscensionOriginSourceHelper.addEcsEntity(source, condP);
        AscensionOriginSourceHelper.addEcsEntity(source, sibling);
        AscensionOriginSourceHelper.addEcsEntity(source, parent);

        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, evolved), "Child + Sibling should evolve");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, sibling), "Sibling consumed into E");

        // Invalidate parent's AddEntry condition so parent revokes child
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, condP);

        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, evolved), "Evolved E must be devolved");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, child), "Revoked child C must be removed");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, sibling),
                "Independent sibling S must survive");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, parent), "Parent P remains");

        assertInvariantsClean(helper, source);
        helper.succeed();
    }

    public static void devolvingParentWithEvolvedChildPreservesCoParent(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier rootP = id("test/root_p");
        Identifier evolvedE = id("test/evolved_e");
        Identifier childX = id("test/child_x");
        Identifier coParentS = id("test/coparent_s");
        Identifier childEvolvedY = id("test/child_evolved_y");

        AscensionOriginSourceHelper.addEcsEntity(source, coParentS);
        AscensionOriginSourceHelper.addEcsEntity(source, rootP);
        helper.assertTrue(AscensionOriginSourceHelper.triggerManualEvolution(source, rootP), "Manual P -> E");

        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, childEvolvedY), "X + S should form Y");

        helper.assertTrue(AscensionOriginSourceHelper.devolveEcsEntity(source, evolvedE), "Devolve E -> P");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, rootP), "P restored");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, coParentS), "Co-parent S preserved");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, childX), "E's child X removed");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, childEvolvedY),
                "Child evolution Y removed");

        assertInvariantsClean(helper, source);
        helper.succeed();
    }

    /**
     * P -[adds if cond_p]-> C; P + C -[manual, cond: cond_z]-> E
     * 1) Remove cond_z after manual evolution -> E stays active.
     * 2) Serialize via writeOriginSourceData -> load into fresh OriginSource via
     * loadOriginSourceData.
     * 3) Verify E is replayed without duplicating C as a root entity.
     */
    public static void saveLoadRoundTrip(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier condP = id("test/cond_p");
        Identifier condZ = id("test/cond_z");
        Identifier p = id("test/save_p");
        Identifier c = id("test/save_c");
        Identifier e = id("test/save_e");

        AscensionOriginSourceHelper.addEcsEntity(source, condP);
        AscensionOriginSourceHelper.addEcsEntity(source, condZ);
        AscensionOriginSourceHelper.addEcsEntity(source, p);

        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, c), "P auto-added C");
        helper.assertTrue(AscensionOriginSourceHelper.triggerManualEvolution(source, p), "Manual P + C -> E");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, e), "E active");

        // Remove cond_z before saving: manual evolution must still replay on reload
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, condZ);

        // Save OriginSource to NBT
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING,
                helper.getLevel().registryAccess());
        source.writeOriginSourceData(out);
        CompoundTag savedTag = out.buildResult();

        // Load into a brand-new OriginSource
        OriginSource reloaded = new OriginSource();
        reloaded.loadOriginSourceData(
                TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), savedTag));

        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(reloaded, e), "Reloaded E active");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(reloaded, p), "Reloaded P unwound & re-consumed");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(reloaded, c), "Reloaded C not duplicated as root");
        helper.assertValueEqual(getHolder(reloaded).getEvolutionHistory().size(), 1, "1 evolution record preserved");

        assertInvariantsClean(helper, source);
        helper.succeed();
    }

    /**
     * Branch 1: A -[auto, cond: cond_a]-> C
     * Branch 2: B -[auto, cond: cond_b]-> C
     * Evolve via Branch 1 -> removing cond_b does nothing; removing cond_a restores
     * A (never B).
     */
    public static void diamondConvergence(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier condA = id("test/cond_a");
        Identifier condB = id("test/cond_b");
        Identifier a = id("test/diamond_a");
        Identifier b = id("test/diamond_b");
        Identifier c = id("test/diamond_c");

        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        AscensionOriginSourceHelper.addEcsEntity(source, condB);
        AscensionOriginSourceHelper.addEcsEntity(source, a);

        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, a), "A consumed");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, c), "C active via Branch 1");

        // Invalidating Branch 2's condition must not affect C reached via Branch 1
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, condB);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, c), "C unaffected by Branch 2 condition");

        // Invalidating Branch 1's condition must devolve C back to A (not B)
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, condA);
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, c), "C devolved");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, a), "Restored to A");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, b), "B never granted");

        assertInvariantsClean(helper, source);
        helper.succeed();
    }

    /**
     * Server OriginSource -> Client OriginSource via ByteBuf patches:
     * 1) Full patch syncs P + auto-added C +
     * AddEcsEntitiesComponent.Data.addedChildren.
     * 2) Partial patch after evolution & revocation syncs added/removed entities
     * and updated child set.
     */
    public static void networkPatchSync(GameTestHelper helper) {
        OriginSource serverSource = spawnTestSubject(helper);
        OriginSource clientSource = new OriginSource();
        RegistryAccess access = helper.getLevel().registryAccess();

        Identifier condP = id("test/cond_p");
        Identifier p = id("test/granter_p");
        Identifier c = id("test/granted_c");
        Identifier s = id("test/independent_s");
        Identifier e = id("test/merged_e");

        // 1. Grant condP + P on server -> auto-adds C
        AscensionOriginSourceHelper.addEcsEntity(serverSource, condP);
        AscensionOriginSourceHelper.addEcsEntity(serverSource, p);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(serverSource, c), "Server has C");

        // Encode & apply full patch to client
        serverSource.startProcess("test_step_1");
        syncPatch(serverSource.resolveFullPatch(), clientSource, access, true);
        serverSource.resolveProcess("test_step_1");

        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(clientSource, p), "Client synced P");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(clientSource, c), "Client synced C");
        helper.assertTrue(
                getAddedChildren(clientSource, p).contains(c),
                "Client synced AddEcsEntitiesComponent.Data.addedChildren");

        // 2. Grant S -> C + S auto-evolves into E on server
        serverSource.startProcess("test_step_2");
        try {
            AscensionOriginSourceHelper.addEcsEntity(serverSource, s);
            helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(serverSource, e), "Server evolved E");
            syncPatch(serverSource.resolvePatch(), clientSource, access, false);
        } finally {
            serverSource.resolveProcess("test_step_2");
        }

        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(clientSource, e), "Client synced E");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(clientSource, c), "Client removed consumed C");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(clientSource, s), "Client removed consumed S");

        // 3. Remove condP -> P revokes C (which devolves E -> C + S and removes C)
        serverSource.startProcess("test_step_3");
        try {
            AscensionOriginSourceHelper.removeEcsEntityFinal(serverSource, condP);
            syncPatch(serverSource.resolvePatch(), clientSource, access, false);
        } finally {
            serverSource.resolveProcess("test_step_3");
        }

        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(clientSource, e), "Client removed devolved E");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(clientSource, s), "Client restored surviving S");
        helper.assertTrue(
                getAddedChildren(clientSource, p).isEmpty(),
                "Client cleared revoked C from P's addedChildren");

        assertInvariantsClean(helper, clientSource, true);
        assertInvariantsClean(helper, serverSource);
        helper.succeed();
    }

    private static void syncPatch(
            OriginSourcePatch patch,
            OriginSource clientTarget,
            RegistryAccess access,
            boolean fullPatch) {
        ByteBuf buf = Unpooled.buffer();
        try {
            if (fullPatch) {
                OriginSourcePatch.fullEncode(patch, buf, access);
            } else {
                OriginSourcePatch.encodePatch(patch, buf, access);
            }
            clientTarget.applyPatch(buf);
        } finally {
            buf.release();
        }
    }

    private static java.util.Set<Identifier> getAddedChildren(OriginSource source, Identifier parentId) {
        var inst = AscensionOriginSourceHelper.getEcsEntity(source, parentId);
        if (inst == null) {
            return java.util.Set.of();
        }
        EcsComponentInstance<?> comp = inst.getComponentHolder().getComponent(AddEcsEntitiesComponent.getIdentifier());
        if (comp != null && comp.getData() instanceof AddEcsEntitiesComponent.Data data) {
            return data.getAddedChildren();
        }
        return java.util.Set.of();
    }

    /**
     * A (abstract, manual: false, target: target_1)
     * B extends A (abstract, overrides manual: true)
     * C extends A (abstract, overrides target: target_2)
     * D extends [B, C] -> keeps manual: true (from B) + target_2 (from C) without A
     * clobbering B.
     */
    public static void diamondInheritance(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier d = id("test/inherit_d");
        Identifier target1 = id("test/inherit_target_1");
        Identifier target2 = id("test/inherit_target_2");

        helper.assertTrue(AscensionOriginSourceHelper.addEcsEntity(source, d), "Grant D");

        // Must NOT auto-evolve (manual: true from B must not be clobbered by A via C)
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, d),
                "D stays manual (not auto-evolved); " + getHolder(source).getEcsEntityIds());
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, target1),
                "Did not auto-evolve to target_1");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, target2),
                "Did not auto-evolve to target_2");

        // Manual evolution must resolve to target_2 (from C)
        helper.assertTrue(AscensionOriginSourceHelper.triggerManualEvolution(source, d), "Manual D -> target_2");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, target2), "Evolved to target_2");

        assertInvariantsClean(helper, source);
        helper.succeed();
    }

    /**
     * Deliberately corrupts holder state (recording an evolution with unarchived
     * consumed parents,
     * a dangling revoking guard, and a phantom addedChild) and verifies
     * verifyInvariants() reports all 3 errors.
     */
    public static void verifyInvariantsCatchesCorruption(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier a = id("test/evo_parent_a");
        Identifier phantom = id("test/phantom_missing_entity");

        // Start from a healthy state (addEcsEntity initializes the holder lazily on
        // fresh mobs)
        AscensionOriginSourceHelper.addEcsEntity(source, a);
        assertInvariantsClean(helper, source);
        EcsEntityHolder holder = getHolder(source);

        // 1. Inject a dangling EvolutionRecord whose consumedId is not in
        // unwoundArchive
        holder.recordEvolutionHistory(new EcsEntityHolder.EvolutionRecord(java.util.Set.of(phantom), a));

        // 2. Leave a stale revokingEntities entry
        holder.beginRevoking(phantom);

        // 3. Inject a phantom child ID into granter_p's AddEcsEntitiesComponent.Data
        Identifier granterP = id("test/granter_p");
        AscensionOriginSourceHelper.addEcsEntity(source, granterP);
        var comp = holder.getEcsEntity(granterP).getComponentHolder()
                .getComponent(AddEcsEntitiesComponent.getIdentifier());
        if (comp != null && comp.getData() instanceof AddEcsEntitiesComponent.Data addData) {
            addData.recordAdded(phantom);
        }

        java.util.List<String> errors = holder.verifyInvariants();
        helper.assertValueEqual(errors.size(), 3, "Expected exactly 3 invariant violations, got: " + errors);

        // Clean up the stale revoking guard so subsequent teardown stays clean
        holder.endRevoking(phantom);

        helper.succeed();
    }

    /**
     * Multi-step reload: P -[manual]-> E1 -[auto]-> E2 -[adds]-> X
     * Save & reload -> E2 + X active; P + E1 archived without duplicating X.
     */
    public static void chainedSaveLoadRoundTrip(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier p = id("test/chain_save_p");
        Identifier e1 = id("test/chain_save_e1");
        Identifier e2 = id("test/chain_save_e2");
        Identifier x = id("test/chain_save_x");

        AscensionOriginSourceHelper.addEcsEntity(source, p);
        helper.assertTrue(AscensionOriginSourceHelper.triggerManualEvolution(source, p), "Manual P -> E1");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, e2), "Auto E1 -> E2");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, x), "E2 auto-added X");

        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING,
                helper.getLevel().registryAccess());
        source.writeOriginSourceData(out);
        CompoundTag savedTag = out.buildResult();

        OriginSource reloaded = new OriginSource();
        reloaded.loadOriginSourceData(
                TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), savedTag));

        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(reloaded, e2), "Reloaded E2 active");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(reloaded, x), "Reloaded X active");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(reloaded, p), "Reloaded P archived");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(reloaded, e1), "Reloaded E1 archived");
        helper.assertValueEqual(getHolder(reloaded).getEcsEntities().size(), 2, "Only E2 and X active");
        assertInvariantsClean(helper, reloaded);

        helper.succeed();
    }

    /**
     * Offline condition invalidation: A -[auto, cond: cond_a]-> B
     * Save -> strip cond_a from NBT (simulating offline condition loss) -> reload
     * reverts to A.
     */
    public static void offlineAutoConditionInvalidated(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier condA = id("test/cond_a");
        Identifier a = id("test/gp_a");
        Identifier b = id("test/gp_b");

        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        AscensionOriginSourceHelper.addEcsEntity(source, a);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, b), "Auto A -> B");

        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING,
                helper.getLevel().registryAccess());
        source.writeOriginSourceData(out);
        CompoundTag savedTag = out.buildResult();

        // Strip cond_a from data_sources ->
        // source_id="ascension:ecs_entity_data_source" -> data -> ecsEntities
        for (var entry : savedTag.getListOrEmpty("data_sources")) {
            if (entry instanceof CompoundTag dsEntry
                    && CoreDataSources.ECS_ENTITY_DATA_SOURCE.getId().toString()
                            .equals(dsEntry.getStringOr("source_id", ""))) {
                dsEntry.getCompoundOrEmpty("data")
                        .getListOrEmpty("ecsEntities")
                        .removeIf(tag -> tag.toString().contains("cond_a"));
            }
        }

        OriginSource reloaded = new OriginSource();
        reloaded.loadOriginSourceData(
                TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), savedTag));

        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(reloaded, a), "Reloaded back as A");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(reloaded, b), "Ineligible auto-evo B skipped");
        assertInvariantsClean(helper, reloaded);

        helper.succeed();
    }

    /**
     * Event cancellation rollback: Canceling EcsEntityEvent.Removed.Pre blocks
     * devolution cleanly.
     */
    public static void preEventCancellationRollback(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier p = id("test/root_p");
        Identifier e = id("test/evolved_e");

        AscensionOriginSourceHelper.addEcsEntity(source, p);
        helper.assertTrue(AscensionOriginSourceHelper.triggerManualEvolution(source, p), "Manual P -> E");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, e), "E active");

        java.util.function.Consumer<net.zic.ascension.api.ascension.event.ecs_entity.EcsEntityEvent.Removed.Pre> blocker = event -> {
            if (event.getSource() == source && event.getEcsEntityInstance().getEcsEntityId().equals(e)) {
                event.setCanceled(true);
            }
        };

        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(blocker);
        try {
            helper.assertFalse(
                    AscensionOriginSourceHelper.devolveEcsEntity(source, e),
                    "Canceled Removed.Pre must abort devolution");
            helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, e), "E remains active");
            helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, p), "P remains archived");
            assertInvariantsClean(helper, source);
        } finally {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(blocker);
        }

        // Once unregistered, devolution succeeds normally
        helper.assertTrue(AscensionOriginSourceHelper.devolveEcsEntity(source, e), "Devolve succeeds after unregister");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, p), "P restored");
        assertInvariantsClean(helper, source);

        helper.succeed();
    }

    /**
     * Shared child ownership: P1 and P2 both declare AddEntry for shared_c.
     * Removing P2 keeps shared_c alive; removing P1 revokes shared_c cleanly.
     */
    public static void sharedChildOwnership(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier p1 = id("test/shared_p1");
        Identifier p2 = id("test/shared_p2");
        Identifier sharedC = id("test/shared_c");

        AscensionOriginSourceHelper.addEcsEntity(source, p1);
        AscensionOriginSourceHelper.addEcsEntity(source, p2);

        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, sharedC), "shared_c granted");
        helper.assertTrue(getAddedChildren(source, p1).contains(sharedC), "P1 claimed ownership of shared_c");
        helper.assertFalse(getAddedChildren(source, p2).contains(sharedC), "P2 did not duplicate shared_c");

        // Removing P2 must leave shared_c intact under P1
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, p2);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, sharedC), "shared_c survives P2 removal");
        assertInvariantsClean(helper, source);

        // Removing P1 revokes shared_c
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, p1);
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, sharedC),
                "shared_c revoked when P1 removed");
        assertInvariantsClean(helper, source);

        helper.succeed();
    }

    /**
     * Hard-removing an evolved target (A + B -> C, then removeEcsEntityFinal(C))
     * must purge its evolutionHistory and unwoundArchive so no orphaned records
     * remain.
     */
    public static void removeEvolvedTargetPurgesHistory(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier a = id("test/evo_parent_a");
        Identifier b = id("test/evo_parent_b");
        Identifier c = id("test/evo_target_c");

        AscensionOriginSourceHelper.addEcsEntity(source, a);
        AscensionOriginSourceHelper.addEcsEntity(source, b);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, c), "A + B -> C");

        // Force-remove C (not devolve)
        helper.assertTrue(AscensionOriginSourceHelper.removeEcsEntityFinal(source, c), "Remove C");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, c), "C removed");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, a), "A not restored on hard remove");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, b), "B not restored on hard remove");
        helper.assertTrue(getHolder(source).getEvolutionHistory().isEmpty(), "Evolution history purged");
        assertInvariantsClean(helper, source);

        helper.succeed();
    }

    /**
     * Duplicate evolution target guard: Branch 1 (diamond_a -> diamond_c)
     * succeeds;
     * Branch 2 (diamond_b -> diamond_c) must stay un-evolved rather than
     * duplicating diamond_c.
     */
    public static void duplicateEvolutionTargetBlocked(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier condA = id("test/cond_a");
        Identifier condB = id("test/cond_b");
        Identifier a = id("test/diamond_a");
        Identifier b = id("test/diamond_b");
        Identifier c = id("test/diamond_c");

        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        AscensionOriginSourceHelper.addEcsEntity(source, condB);
        AscensionOriginSourceHelper.addEcsEntity(source, a);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, c), "Branch 1 formed C");

        // Grant Branch 2 while C is already active -> must be blocked
        AscensionOriginSourceHelper.addEcsEntity(source, b);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, b), "Branch 2 B stays un-evolved");
        helper.assertValueEqual(getHolder(source).getEcsEntities().size(), 4,
                "condA, condB, C, B active (no duplicate C)");
        assertInvariantsClean(helper, source);

        helper.succeed();
    }

    /**
     * Re-evolution cycle: A + cond_a -> B, remove cond_a -> devolves to A,
     * re-grant cond_a -> A's restored event listeners trigger re-evolution back to
     * B.
     */
    public static void reEvolutionAfterDevolution(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier condA = id("test/cond_a");
        Identifier a = id("test/gp_a");
        Identifier b = id("test/gp_b");

        // Cycle 1: evolve A -> B
        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        AscensionOriginSourceHelper.addEcsEntity(source, a);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, b), "First evolution A -> B");

        // Devolve B -> A
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, condA);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, a), "Devolved to A");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, b), "B removed");
        assertInvariantsClean(helper, source);

        // Cycle 2: re-grant cond_a -> restored A must re-evolve to B
        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, a), "Restored A re-consumed");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, b), "Second evolution A -> B");
        assertInvariantsClean(helper, source);

        helper.succeed();
    }

    /**
     * Duplicate AddEntry targets (OR semantics):
     * P declares two AddEntries for shared_c (cond_a OR cond_b).
     * Removing cond_a keeps shared_c alive; removing cond_b afterward revokes
     * shared_c.
     */
    public static void duplicateAddEntriesOrSemantics(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier condA = id("test/cond_a");
        Identifier condB = id("test/cond_b");
        Identifier p = id("test/or_granter_p");
        Identifier sharedC = id("test/shared_c");

        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        AscensionOriginSourceHelper.addEcsEntity(source, condB);
        AscensionOriginSourceHelper.addEcsEntity(source, p);

        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, sharedC), "shared_c granted once");
        helper.assertValueEqual(getHolder(source).getEcsEntities().size(), 4,
                "condA, condB, P, sharedC (no duplicate)");

        // Drop first condition -> second condition still satisfies OR gate
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, condA);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, sharedC), "shared_c survives via cond_b");
        assertInvariantsClean(helper, source);

        // Drop second condition -> both fail, shared_c revoked
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, condB);
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, sharedC),
                "shared_c revoked when both fail");
        assertInvariantsClean(helper, source);

        helper.succeed();
    }

    /**
     * Failed manual evolution guard:
     * Calling triggerManualEvolution when condition (cond_z) or required_entities
     * (save_c) is missing
     * returns false without mutating holder state or history.
     */
    public static void failedManualEvolutionNoSideEffects(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier z = id("test/ggp_z"); // requires cond_z for manual evolution

        AscensionOriginSourceHelper.addEcsEntity(source, z);
        helper.assertFalse(
                AscensionOriginSourceHelper.triggerManualEvolution(source, z),
                "Manual Z -> A must fail without cond_z");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, z), "Z stays active");
        helper.assertTrue(getHolder(source).getEvolutionHistory().isEmpty(), "No evolution history recorded");
        assertInvariantsClean(helper, source);

        helper.succeed();
    }

    /**
     * Multi-tick lifecycle:
     * Tick 0: grant A
     * Tick 5: grant cond_a -> A auto-evolves into C
     * Tick 10: remove cond_a -> C auto-devolves back to A
     */
    public static void multiTickEvolutionAndDevolution(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier condA = id("test/cond_a");
        Identifier a = id("test/diamond_a");
        Identifier c = id("test/diamond_c");

        // Tick 0
        AscensionOriginSourceHelper.addEcsEntity(source, a);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, a), "Tick 0: A granted");

        // Tick 5
        helper.runAfterDelay(5, () -> {
            AscensionOriginSourceHelper.addEcsEntity(source, condA);
            helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, a), "Tick 5: A consumed");
            helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, c), "Tick 5: C formed");
            assertInvariantsClean(helper, source);
        });

        // Tick 10
        helper.runAfterDelay(10, () -> {
            AscensionOriginSourceHelper.removeEcsEntityFinal(source, condA);
            helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, a), "Tick 10: A restored");
            helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, c), "Tick 10: C devolved");
            assertInvariantsClean(helper, source);
            helper.succeed();
        });
    }

    private static boolean addRuntimeEntity(
            OriginSource source,
            RegistryAccess access,
            Identifier entityId,
            EcsEntity entity) {
        EcsEntityInstance instance = EcsEntityInstance.create(entityId, entity, access);
        return AscensionOriginSourceHelper.addEcsEntity(source, instance);
    }

    // ── RequirementComponent Edge-Case Tests ─────────────────────────────────

    /**
     * Basic lifecycle:
     * Adding an entity whose RequirementComponent is false suspends it immediately.
     * Granting the required entity wakes it up; removing it suspends it again.
     */
    public static void requirementSuspendAndUnsuspend(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        RegistryAccess access = helper.getLevel().registryAccess();
        Identifier condA = id("test/cond_a");
        Identifier gatedId = id("test/req_gated_entity");

        EcsEntity gatedEntity = new EcsEntity(
                Optional.empty(),
                Map.of(RequirementComponent.getIdentifier(),
                        new RequirementComponent(new SisterEntityPredicate(condA, Optional.empty()))));

        // Add while condA is missing -> suspends immediately
        addRuntimeEntity(source, access, gatedId, gatedEntity);
        EcsEntityHolder holder = getHolder(source);
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, gatedId),
                "Gated entity must not be active while cond_a is missing");
        helper.assertTrue(holder.isSuspended(gatedId),
                "Gated entity must be in suspendedArchive");
        assertInvariantsClean(helper, source);

        // Grant condA -> RequirementSystem unsuspends gatedId
        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, gatedId),
                "Gated entity must unsuspend when cond_a is added");
        helper.assertFalse(holder.isSuspended(gatedId),
                "Gated entity removed from suspendedArchive");
        assertInvariantsClean(helper, source);

        // Remove condA -> RequirementSystem suspends gatedId again
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, condA);
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, gatedId),
                "Gated entity must re-suspend when cond_a is removed");
        helper.assertTrue(holder.isSuspended(gatedId),
                "Gated entity returned to suspendedArchive");
        assertInvariantsClean(helper, source);

        helper.succeed();
    }

    /**
     * Child revocation & restoration:
     * Parent has RequirementComponent (cond_a) + AddEcsEntitiesComponent
     * (granted_leaf_child).
     * Failing cond_a suspends parent and revokes child; restoring cond_a restores
     * both.
     */
    public static void requirementRevokesAndRestoresChildren(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        RegistryAccess access = helper.getLevel().registryAccess();
        Identifier condA = id("test/cond_a");
        Identifier parentId = id("test/req_parent_with_child");
        Identifier leafChild = id("test/granted_leaf_child");

        AscensionOriginSourceHelper.addEcsEntity(source, condA);

        EcsEntity parentEntity = new EcsEntity(
                Optional.empty(),
                Map.of(
                        RequirementComponent.getIdentifier(),
                        new RequirementComponent(new SisterEntityPredicate(condA, Optional.empty())),
                        AddEcsEntitiesComponent.getIdentifier(),
                        new AddEcsEntitiesComponent(List.of(
                                new AddEcsEntitiesComponent.AddEntry(leafChild, Optional.empty())))));

        helper.assertTrue(addRuntimeEntity(source, access, parentId, parentEntity), "Add gated parent");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, parentId), "Parent active");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, leafChild), "Child granted");

        // Remove condA -> parent suspends and child is revoked
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, condA);
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, parentId), "Parent suspended");
        helper.assertTrue(getHolder(source).isSuspended(parentId), "Parent in suspendedArchive");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, leafChild),
                "Child entity must be revoked when parent suspends");
        assertInvariantsClean(helper, source);

        // Re-add condA -> parent unsuspends and re-expands child
        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, parentId), "Parent unsuspended");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, leafChild),
                "Child entity must be re-granted when parent unsuspends");
        assertInvariantsClean(helper, source);

        helper.succeed();
    }

    /**
     * Devolve-first on automatic evolution:
     * Entity A has RequirementComponent(cond_a) and auto-evolves into B when cond_b
     * is present.
     * Removing cond_a devolves B -> A first, then suspends A. Re-adding cond_a
     * unsuspends A -> B.
     */
    public static void requirementDevolvesAutoEvolutionFirst(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        RegistryAccess access = helper.getLevel().registryAccess();
        Identifier condA = id("test/cond_a");
        Identifier condB = id("test/cond_b");
        Identifier baseA = id("test/req_auto_evo_a");
        Identifier targetB = id("test/evolved_blank_form");

        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        AscensionOriginSourceHelper.addEcsEntity(source, condB);

        EcsEntity entityA = new EcsEntity(
                Optional.empty(),
                Map.of(
                        RequirementComponent.getIdentifier(),
                        new RequirementComponent(new SisterEntityPredicate(condA, Optional.empty())),
                        MultiEvolutionComponent.getIdentifier(),
                        MultiEvolutionComponent.ofPredicate(
                                List.of(),
                                targetB,
                                Optional.of(new SisterEntityPredicate(condB, Optional.empty())),
                                false)));

        addRuntimeEntity(source, access, baseA, entityA);
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, baseA), "A evolved into B");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, targetB), "B is active");
        assertInvariantsClean(helper, source);

        // Remove condA -> B must auto-devolve back to A, and A must immediately suspend
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, condA);
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, targetB),
                "Evolved B must devolve when ancestor A's RequirementComponent fails");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, baseA),
                "Restored A must immediately suspend while cond_a is missing");
        helper.assertTrue(getHolder(source).isSuspended(baseA),
                "A must sit in suspendedArchive after devolution");
        helper.assertTrue(getHolder(source).getEvolutionHistory().isEmpty(),
                "Evolution history unwound cleanly");
        assertInvariantsClean(helper, source);

        // Re-add condA -> A unsuspends and auto-evolves back into B (since condB is
        // still present)
        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        helper.assertFalse(getHolder(source).isSuspended(baseA), "A unsuspended");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, targetB),
                "A re-evolved into B after unsuspending");
        assertInvariantsClean(helper, source);

        helper.succeed();
    }

    /**
     * Manual evolution wall:
     * Entity A has RequirementComponent(cond_a) and manually evolves into B.
     * Removing cond_a must NOT breach the manual evolution wall (B stays active).
     */
    public static void requirementRespectsManualEvolutionWall(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        RegistryAccess access = helper.getLevel().registryAccess();
        Identifier condA = id("test/cond_a");
        Identifier manualA = id("test/req_manual_evo_a");
        Identifier targetB = id("test/evolved_blank_form");

        AscensionOriginSourceHelper.addEcsEntity(source, condA);

        EcsEntity entityA = new EcsEntity(
                Optional.empty(),
                Map.of(
                        RequirementComponent.getIdentifier(),
                        new RequirementComponent(new SisterEntityPredicate(condA, Optional.empty())),
                        MultiEvolutionComponent.getIdentifier(),
                        new MultiEvolutionComponent(
                                List.of(),
                                targetB,
                                Optional.empty(),
                                true)));

        addRuntimeEntity(source, access, manualA, entityA);
        helper.assertTrue(AscensionOriginSourceHelper.triggerManualEvolution(source, manualA),
                "Manual A -> B succeeded");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, targetB), "B active");

        // Remove condA -> manual evolution wall must block auto-devolution
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, condA);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, targetB),
                "Manual evolution wall must keep B active even when archived A's requirement fails");
        helper.assertFalse(getHolder(source).isSuspended(manualA),
                "Archived manual parent must not move to suspendedArchive");
        assertInvariantsClean(helper, source);

        helper.succeed();
    }

    /**
     * Full NBT Save/Load persistence while suspended:
     * A root entity suspended due to a false RequirementComponent survives
     * TagValueOutput ->
     * TagValueInput reload in suspendedArchive, and wakes up once cond_a is granted
     * post-load.
     */
    public static void requirementSaveLoadWhileSuspended(GameTestHelper helper) {
        OriginSource serverSource = spawnTestSubject(helper);
        RegistryAccess access = helper.getLevel().registryAccess();
        Identifier condA = id("test/cond_a");
        Identifier gatedId = id("test/req_save_suspended");

        // Add registered gated entity while condA is missing -> suspends immediately
        AscensionOriginSourceHelper.addEcsEntity(serverSource, gatedId);
        EcsEntityHolder serverHolder = getHolder(serverSource);
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(serverSource, gatedId),
                "Gated entity inactive before save");
        helper.assertTrue(serverHolder.isSuspended(gatedId),
                "Gated entity in suspendedArchive before save");

        // Save OriginSource to NBT
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, access);
        serverSource.writeOriginSourceData(out);
        CompoundTag savedTag = out.buildResult();

        // Reload into a fresh OriginSource
        OriginSource reloaded = new OriginSource();
        reloaded.loadOriginSourceData(TagValueInput.create(ProblemReporter.DISCARDING, access, savedTag));

        EcsEntityHolder reloadedHolder = getHolder(reloaded);
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(reloaded, gatedId),
                "Reloaded gated entity must stay inactive while cond_a is still missing");
        helper.assertTrue(reloadedHolder.isSuspended(gatedId),
                "Reloaded gated entity must be restored into suspendedArchive");
        assertInvariantsClean(helper, reloaded);

        // Grant cond_a after reload -> suspended entity wakes up cleanly
        AscensionOriginSourceHelper.addEcsEntity(reloaded, condA);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(reloaded, gatedId),
                "Reloaded suspended entity must unsuspend once cond_a is added");
        helper.assertFalse(reloadedHolder.isSuspended(gatedId),
                "Reloaded entity cleared from suspendedArchive");
        assertInvariantsClean(helper, reloaded);

        helper.succeed();
    }

    /**
     * Client network patch sync:
     * Suspending an active entity sends a removal patch to the client;
     * unsuspending sends an addition patch back to the client.
     */
    public static void requirementNetworkPatchSync(GameTestHelper helper) {
        OriginSource serverSource = spawnTestSubject(helper);
        OriginSource clientSource = new OriginSource();
        RegistryAccess access = helper.getLevel().registryAccess();
        Identifier condA = id("test/cond_a");
        Identifier gatedId = id("test/req_save_suspended");
        AscensionOriginSourceHelper.addEcsEntity(serverSource, condA);
        AscensionOriginSourceHelper.addEcsEntity(serverSource, gatedId);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(serverSource, gatedId), "Server active");
        // Full sync -> client has gatedId
        serverSource.startProcess("req_sync_init");
        syncPatch(serverSource.resolveFullPatch(), clientSource, access, true);
        serverSource.resolveProcess("req_sync_init");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(clientSource, gatedId), "Client synced active");
        // Remove condA -> server suspends gatedId -> partial patch removes gatedId on
        // client
        serverSource.startProcess("req_sync_suspend");
        try {
            AscensionOriginSourceHelper.removeEcsEntityFinal(serverSource, condA);
            syncPatch(serverSource.resolvePatch(), clientSource, access, false);
        } finally {
            serverSource.resolveProcess("req_sync_suspend");
        }
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(clientSource, gatedId),
                "Client removed suspended entity via partial patch");
        assertInvariantsClean(helper, clientSource, true);
        // Re-add condA -> server unsuspends gatedId -> partial patch re-adds gatedId on
        // client
        serverSource.startProcess("req_sync_unsuspend");
        try {
            AscensionOriginSourceHelper.addEcsEntity(serverSource, condA);
            syncPatch(serverSource.resolvePatch(), clientSource, access, false);
        } finally {
            serverSource.resolveProcess("req_sync_unsuspend");
        }
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(clientSource, gatedId),
                "Client restored unsuspended entity via partial patch");
        assertInvariantsClean(helper, clientSource, true);
        assertInvariantsClean(helper, serverSource);
        helper.succeed();
    }

    /**
     * Idempotency while suspended:
     * Attempting to add an entity that is already in suspendedArchive must return
     * false
     * without duplicating entries or corrupting invariant indices.
     */
    public static void requirementDuplicateAddWhileSuspended(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        RegistryAccess access = helper.getLevel().registryAccess();
        Identifier condA = id("test/cond_a");
        Identifier gatedId = id("test/req_dup_suspended");
        EcsEntity gatedEntity = new EcsEntity(
                Optional.empty(),
                Map.of(RequirementComponent.getIdentifier(),
                        new RequirementComponent(new SisterEntityPredicate(condA, Optional.empty()))));
        addRuntimeEntity(source, access, gatedId, gatedEntity);
        helper.assertTrue(getHolder(source).isSuspended(gatedId), "Entity initially suspended");
        // Second add attempt while suspended must fail cleanly
        helper.assertFalse(addRuntimeEntity(source, access, gatedId, gatedEntity),
                "Re-adding an already suspended entity must return false");
        helper.assertValueEqual(getHolder(source).getSuspendedEntities().size(), 1,
                "Only 1 instance in suspendedArchive");
        assertInvariantsClean(helper, source);
        helper.succeed();
    }

    /**
     * Manual devolution into a parent whose RequirementComponent is false:
     * Entity A has RequirementComponent(cond_a) +
     * AddEcsEntitiesComponent(granted_leaf_child)
     * and manually evolves into B.
     * Removing cond_a keeps B active (manual wall). Manually devolving B restores
     * A,
     * which immediately suspends itself and does NOT grant its child until cond_a
     * returns.
     */
    public static void requirementManualDevolutionWithFalseRequirement(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        RegistryAccess access = helper.getLevel().registryAccess();
        Identifier condA = id("test/cond_a");
        Identifier manualA = id("test/req_manual_devolve_parent");
        Identifier leafChild = id("test/granted_leaf_child");
        Identifier targetB = id("test/evolved_blank_form");

        AscensionOriginSourceHelper.addEcsEntity(source, condA);

        EcsEntity entityA = new EcsEntity(
                Optional.empty(),
                Map.of(
                        RequirementComponent.getIdentifier(),
                        new RequirementComponent(new SisterEntityPredicate(condA, Optional.empty())),
                        AddEcsEntitiesComponent.getIdentifier(),
                        new AddEcsEntitiesComponent(List.of(
                                new AddEcsEntitiesComponent.AddEntry(leafChild, Optional.empty()))),
                        MultiEvolutionComponent.getIdentifier(),
                        new MultiEvolutionComponent(
                                List.of(),
                                targetB,
                                Optional.empty(),
                                true)));

        addRuntimeEntity(source, access, manualA, entityA);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, leafChild), "A granted child initially");

        // Manual evolution A -> B (leafChild persists across evolution)
        helper.assertTrue(AscensionOriginSourceHelper.triggerManualEvolution(source, manualA),
                "Manual A -> B succeeded");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, targetB), "B active");

        // Remove cond_a while B is active -> manual wall keeps B active
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, condA);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, targetB),
                "B stays active behind manual evolution wall");

        // Manually devolve B -> restores A, which immediately suspends because cond_a
        // is missing
        helper.assertTrue(AscensionOriginSourceHelper.devolveEcsEntity(source, targetB),
                "Manual devolution B -> A succeeded");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, targetB), "B removed");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, manualA),
                "Restored A must immediately suspend while cond_a is false");
        helper.assertTrue(getHolder(source).isSuspended(manualA),
                "Restored A is in suspendedArchive");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, leafChild),
                "Suspended A must not leave leafChild active while requirement is false");
        assertInvariantsClean(helper, source);

        // Re-add cond_a -> suspended A wakes up and expands leafChild
        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, manualA),
                "A unsuspends once cond_a is restored");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, leafChild),
                "A expands leafChild after unsuspending");
        assertInvariantsClean(helper, source);

        helper.succeed();
    }

    /**
     * Shared child reclamation across parent suspension:
     * {@code P1} (gated by {@code RequirementComponent(cond_a)}) and {@code P2}
     * (unconditional) both declare an {@code AddEntry} for {@code shared_c}.
     * When {@code cond_a} is removed and {@code P1} suspends, {@code P1} revokes
     * {@code shared_c}, and {@code evaluateAddsFixedPoint} immediately allows
     * {@code P2} to reclaim and keep {@code shared_c} active.
     */
    public static void requirementSharedChildReclaimedByActiveCoParent(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        RegistryAccess access = helper.getLevel().registryAccess();
        Identifier condA = id("test/cond_a");
        Identifier gatedP1 = id("test/req_shared_p1");
        Identifier unconditionalP2 = id("test/shared_p2");
        Identifier sharedC = id("test/shared_c");

        AscensionOriginSourceHelper.addEcsEntity(source, condA);

        EcsEntity p1Entity = new EcsEntity(
                Optional.empty(),
                Map.of(
                        RequirementComponent.getIdentifier(),
                        new RequirementComponent(new SisterEntityPredicate(condA, Optional.empty())),
                        AddEcsEntitiesComponent.getIdentifier(),
                        new AddEcsEntitiesComponent(List.of(
                                new AddEcsEntitiesComponent.AddEntry(sharedC, Optional.empty())))));

        addRuntimeEntity(source, access, gatedP1, p1Entity);
        AscensionOriginSourceHelper.addEcsEntity(source, unconditionalP2);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, sharedC), "shared_c active");

        // Suspend P1 -> P2 must reclaim and keep shared_c active via
        // evaluateAddsFixedPoint
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, condA);
        helper.assertTrue(getHolder(source).isSuspended(gatedP1), "P1 suspended");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, sharedC),
                "Active co-parent P2 must keep shared_c active after P1 suspends");
        assertInvariantsClean(helper, source);

        helper.succeed();
    }

    /**
     * Multi-parent automatic evolution where one parent fails its requirement:
     * {@code P1} (gated by {@code RequirementComponent(cond_a)}) + {@code P2}
     * auto-evolve into {@code TargetC}.
     * When {@code cond_a} is removed, {@code TargetC} devolves back into
     * {@code P1 + P2},
     * {@code P1} immediately suspends into {@code suspendedArchive}, and {@code P2}
     * remains active independently until {@code cond_a} returns and re-triggers
     * evolution.
     */
    public static void requirementMultiParentAutoEvolutionDevolution(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        RegistryAccess access = helper.getLevel().registryAccess();
        Identifier condA = id("test/cond_a");
        Identifier p1 = id("test/req_multi_p1");
        Identifier p2 = id("test/req_multi_p2");
        Identifier targetC = id("test/evolved_blank_form");

        AscensionOriginSourceHelper.addEcsEntity(source, condA);

        EcsEntity entityP1 = new EcsEntity(
                Optional.empty(),
                Map.of(
                        RequirementComponent.getIdentifier(),
                        new RequirementComponent(new SisterEntityPredicate(condA, Optional.empty())),
                        MultiEvolutionComponent.getIdentifier(),
                        new MultiEvolutionComponent(List.of(p2), targetC, Optional.empty(), false)));
        EcsEntity entityP2 = new EcsEntity(Optional.empty(), Map.of());

        addRuntimeEntity(source, access, p1, entityP1);
        addRuntimeEntity(source, access, p2, entityP2);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, targetC), "P1 + P2 -> TargetC");

        // Fail P1's requirement -> TargetC devolves, P1 suspends, P2 survives active
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, condA);
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, targetC), "TargetC devolved");
        helper.assertTrue(getHolder(source).isSuspended(p1), "P1 suspended");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, p2), "P2 remains active");
        assertInvariantsClean(helper, source);

        // Restore cond_a -> P1 unsuspends and re-evolves with P2 into TargetC
        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, targetC),
                "P1 + P2 re-evolved into TargetC after P1 unsuspended");
        assertInvariantsClean(helper, source);

        helper.succeed();
    }

    /**
     * Permanent removal of a suspended entity:
     * Calling {@code removeEcsEntityFinal} on an entity sitting in
     * {@code suspendedArchive}
     * purges it from the archive, unregisters its event listeners, and ensures it
     * does
     * not resurrect later when its former {@code RequirementComponent} condition
     * becomes true.
     */
    public static void requirementHardRemoveWhileSuspended(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        RegistryAccess access = helper.getLevel().registryAccess();
        Identifier condA = id("test/cond_a");
        Identifier gatedId = id("test/req_hard_remove_suspended");

        EcsEntity gatedEntity = new EcsEntity(
                Optional.empty(),
                Map.of(RequirementComponent.getIdentifier(),
                        new RequirementComponent(new SisterEntityPredicate(condA, Optional.empty()))));

        addRuntimeEntity(source, access, gatedId, gatedEntity);
        helper.assertTrue(getHolder(source).isSuspended(gatedId), "Entity suspended");

        // Hard remove while suspended
        helper.assertTrue(AscensionOriginSourceHelper.removeEcsEntityFinal(source, gatedId),
                "removeEcsEntityFinal succeeds on suspended entity");
        helper.assertFalse(getHolder(source).isSuspended(gatedId), "Cleared from suspendedArchive");
        assertInvariantsClean(helper, source);

        // Granting condA later must NOT resurrect the permanently removed entity
        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, gatedId),
                "Hard-removed suspended entity must never resurrect");
        assertInvariantsClean(helper, source);

        helper.succeed();
    }

    /**
     * Lifecycle hook cleanup across suspension and unsuspension:
     * Uses registered {@code test/req_benefit_entity} (RequirementComponent(cond_a)
     * + StatComponent(+25 flat spirit)). Must not grant its stat while initially
     * suspended, grants it upon unsuspending, and revokes it cleanly via
     * {@code onRemoved} when re-suspended.
     */
    public static void requirementStripsAndRestoresSkillsAndStats(GameTestHelper helper) {
        Zombie subject = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 2, 1);
        OriginSource source = AscensionOriginSourceHelper.getEntitySource(subject);
        helper.assertTrue(source != null, "Subject must have an OriginSource");

        Identifier condA = id("test/cond_a");
        Identifier gatedId = id("test/req_benefit_entity");
        Stat spiritStat = ZenithStatHelper.stat(SPIRIT_STAT);
        helper.assertTrue(spiritStat != null, "ascension:spirit stat must exist");

        double baseValue = getStatValue(subject, spiritStat);

        // Add while condA missing -> suspended -> stat bonus must NOT be applied
        AscensionOriginSourceHelper.addEcsEntity(source, gatedId);
        helper.assertTrue(getHolder(source).isSuspended(gatedId), "Entity initially suspended");
        assertApprox(helper, getStatValue(subject, spiritStat), baseValue,
                "Suspended entity must not apply stat bonus");

        // Add condA -> unsuspends -> +25 stat applied
        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, gatedId), "Entity unsuspended");
        double boostedValue = getStatValue(subject, spiritStat);
        helper.assertTrue(boostedValue > baseValue,
                "Unsuspended entity applies spirit stat bonus (" + baseValue + " -> " + boostedValue + ")");

        // Remove condA -> suspends -> stat bonus stripped back to base
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, condA);
        helper.assertTrue(getHolder(source).isSuspended(gatedId), "Entity re-suspended");
        assertApprox(helper, getStatValue(subject, spiritStat), baseValue,
                "Suspending entity strips stat bonus");

        assertInvariantsClean(helper, source);
        helper.succeed();
    }

    /**
     * Auto-added child with its own failing {@code RequirementComponent}:
     * An unconditional parent grants a child whose
     * {@code RequirementComponent(cond_a)}
     * is currently false. Verifies that the child immediately suspends into
     * {@code suspendedArchive} without triggering an infinite grant/suspend loop in
     * {@code evaluateAddsFixedPoint}, and wakes up cleanly once {@code cond_a} is
     * granted.
     */
    public static void requirementOnAutoAddedChildNoLoop(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        RegistryAccess access = helper.getLevel().registryAccess();
        Identifier condA = id("test/cond_a");
        Identifier parentId = id("test/req_parent_of_gated_child");
        Identifier gatedChildId = id("test/req_save_suspended");

        EcsEntity parentEntity = new EcsEntity(
                Optional.empty(),
                Map.of(AddEcsEntitiesComponent.getIdentifier(),
                        new AddEcsEntitiesComponent(List.of(
                                new AddEcsEntitiesComponent.AddEntry(gatedChildId, Optional.empty())))));

        // Add parent while cond_a is absent -> child is granted then immediately
        // suspended without infinite loop
        addRuntimeEntity(source, access, parentId, parentEntity);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, parentId), "Parent stays active");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, gatedChildId), "Child suspended");
        helper.assertTrue(getHolder(source).isSuspended(gatedChildId), "Child in suspendedArchive");
        assertInvariantsClean(helper, source);
        // Add cond_a -> child unsuspends cleanly
        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, gatedChildId), "Child unsuspended");
        assertInvariantsClean(helper, source);
        helper.succeed();
    }

    /**
     * SisterEntityPredicate visibility while suspended:
     * Unlike {@code unwoundArchive} evolution ancestors, a suspended entity in
     * {@code suspendedArchive} is disabled and must NOT satisfy
     * {@code SisterEntityPredicate} checks on other entities.
     */
    public static void requirementSuspendedEntityInvisibleToSisterPredicate(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        RegistryAccess access = helper.getLevel().registryAccess();
        Identifier condA = id("test/cond_a");
        Identifier gatedId = id("test/req_sister_target");

        EcsEntity gatedEntity = new EcsEntity(
                Optional.empty(),
                Map.of(RequirementComponent.getIdentifier(),
                        new RequirementComponent(new SisterEntityPredicate(condA, Optional.empty()))));

        var sisterPred = new SisterEntityPredicate(gatedId, Optional.empty());

        // Add while condA missing -> suspended -> SisterEntityPredicate must be false
        addRuntimeEntity(source, access, gatedId, gatedEntity);
        helper.assertTrue(getHolder(source).isSuspended(gatedId), "Entity suspended");
        helper.assertFalse(sisterPred.check(source, null),
                "SisterEntityPredicate must return false for a suspended entity");

        // Grant condA -> unsuspended -> SisterEntityPredicate becomes true
        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        helper.assertTrue(sisterPred.check(source, null),
                "SisterEntityPredicate must return true once entity unsuspends");

        // Remove condA -> re-suspended -> SisterEntityPredicate returns false again
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, condA);
        helper.assertFalse(sisterPred.check(source, null),
                "SisterEntityPredicate must return false again after re-suspension");

        assertInvariantsClean(helper, source);
        helper.succeed();
    }

    /**
     * Automatic evolution devolution & suspension using registered JSON entities:
     * {@code req_evo_reload_parent} (RequirementComponent(cond_a)) auto-evolves
     * into
     * {@code evolved_blank_form} when {@code cond_b} is present.
     * Removing {@code cond_a} devolves
     * {@code evolved_blank_form -> req_evo_reload_parent}
     * and immediately suspends {@code req_evo_reload_parent}.
     */
    public static void requirementMultiStepChainDevolvesAndSuspends(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier condA = id("test/cond_a");
        Identifier condB = id("test/cond_b");
        Identifier stepA = id("test/req_evo_reload_parent");
        Identifier stepB = id("test/evolved_blank_form");

        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        AscensionOriginSourceHelper.addEcsEntity(source, condB);
        AscensionOriginSourceHelper.addEcsEntity(source, stepA);

        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, stepB),
                "req_evo_reload_parent -> evolved_blank_form active");
        helper.assertValueEqual(getHolder(source).getEvolutionHistory().size(), 1, "1 evolution record");

        // Fail A's RequirementComponent(cond_a) -> B devolves to A, then A suspends
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, condA);
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, stepB), "evolved_blank_form devolved");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, stepA), "req_evo_reload_parent suspended");
        helper.assertTrue(getHolder(source).isSuspended(stepA), "req_evo_reload_parent in suspendedArchive");
        helper.assertTrue(getHolder(source).getEvolutionHistory().isEmpty(), "All evolution records unwound");
        assertInvariantsClean(helper, source);

        helper.succeed();
    }

    /**
     * Pre-event cancellation during unsuspension:
     * Canceling {@code EcsEntityEvent.Added.Pre} while a suspended entity attempts
     * to
     * wake up must abort unsuspension and leave the entity safely in
     * {@code suspendedArchive}.
     */
    public static void requirementPreAddedCancelKeepsEntitySuspended(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        RegistryAccess access = helper.getLevel().registryAccess();
        Identifier condA = id("test/cond_a");
        Identifier gatedId = id("test/req_cancel_unsuspend");

        EcsEntity gatedEntity = new EcsEntity(
                Optional.empty(),
                Map.of(RequirementComponent.getIdentifier(),
                        new RequirementComponent(new SisterEntityPredicate(condA, Optional.empty()))));

        addRuntimeEntity(source, access, gatedId, gatedEntity);
        helper.assertTrue(getHolder(source).isSuspended(gatedId), "Initially suspended");

        java.util.function.Consumer<net.zic.ascension.api.ascension.event.ecs_entity.EcsEntityEvent.Added.Pre> blocker = event -> {
            if (event.getSource() == source && event.getEcsEntityInstance().getEcsEntityId().equals(gatedId)) {
                event.setCanceled(true);
            }
        };
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(blocker);
        try {
            AscensionOriginSourceHelper.addEcsEntity(source, condA);
            helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, gatedId),
                    "Canceled Added.Pre must prevent unsuspension");
            helper.assertTrue(getHolder(source).isSuspended(gatedId),
                    "Entity must remain in suspendedArchive when Added.Pre is canceled");
            assertInvariantsClean(helper, source);
        } finally {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(blocker);
        }

        helper.succeed();
    }

    /**
     * Full holder load/clear teardown with suspended entities:
     * Calling {@code clearForLoad()} while entities sit in {@code suspendedArchive}
     * must clear suspended entries, invariant indices, and event listeners cleanly.
     */
    public static void requirementClearForLoadCleansSuspendedState(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        RegistryAccess access = helper.getLevel().registryAccess();
        Identifier condA = id("test/cond_a");
        Identifier gatedId = id("test/req_clear_suspended");

        EcsEntity gatedEntity = new EcsEntity(
                Optional.empty(),
                Map.of(RequirementComponent.getIdentifier(),
                        new RequirementComponent(new SisterEntityPredicate(condA, Optional.empty()))));

        addRuntimeEntity(source, access, gatedId, gatedEntity);
        EcsEntityHolder holder = getHolder(source);
        helper.assertTrue(holder.isSuspended(gatedId), "Entity suspended");

        holder.clearForLoad();
        helper.assertFalse(holder.isSuspended(gatedId), "suspendedArchive cleared on clearForLoad");
        helper.assertTrue(holder.getSuspendedEntities().isEmpty(), "No suspended entities remain");
        assertInvariantsClean(helper, source);

        helper.succeed();
    }

    /**
     * Save/load round-trip of an active evolution whose archived parent has
     * RequirementComponent:
     * {@code req_evo_reload_parent} (gated by {@code cond_a}) auto-evolves into
     * {@code evolved_blank_form} when {@code cond_b} is present.
     * After saving and reloading into a fresh {@code OriginSource}, removing
     * {@code cond_a}
     * must still trigger ancestor recheck on {@code evolved_blank_form}, devolving
     * it back
     * to {@code req_evo_reload_parent} and immediately suspending it.
     */
    public static void requirementReloadActiveEvolutionAncestorListener(GameTestHelper helper) {
        OriginSource serverSource = spawnTestSubject(helper);
        RegistryAccess access = helper.getLevel().registryAccess();
        Identifier condA = id("test/cond_a");
        Identifier condB = id("test/cond_b");
        Identifier parentA = id("test/req_evo_reload_parent");
        Identifier targetB = id("test/evolved_blank_form");

        AscensionOriginSourceHelper.addEcsEntity(serverSource, condA);
        AscensionOriginSourceHelper.addEcsEntity(serverSource, condB);
        AscensionOriginSourceHelper.addEcsEntity(serverSource, parentA);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(serverSource, targetB),
                "A evolved into B before save");

        // Save OriginSource to NBT
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, access);
        serverSource.writeOriginSourceData(out);
        CompoundTag savedTag = out.buildResult();

        // Reload into a fresh OriginSource
        OriginSource reloaded = new OriginSource();
        reloaded.loadOriginSourceData(TagValueInput.create(ProblemReporter.DISCARDING, access, savedTag));
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(reloaded, targetB),
                "Reloaded source replayed A -> B evolution");
        assertInvariantsClean(helper, reloaded);

        // Remove cond_a after reload -> B must receive the event, devolve to A, and A
        // must suspend
        AscensionOriginSourceHelper.removeEcsEntityFinal(reloaded, condA);
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(reloaded, targetB),
                "Reloaded B must devolve when archived A's RequirementComponent fails");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(reloaded, parentA),
                "Restored A must immediately suspend");
        helper.assertTrue(getHolder(reloaded).isSuspended(parentA),
                "Restored A must sit in suspendedArchive after reload devolution");
        assertInvariantsClean(helper, reloaded);

        helper.succeed();
    }
}
