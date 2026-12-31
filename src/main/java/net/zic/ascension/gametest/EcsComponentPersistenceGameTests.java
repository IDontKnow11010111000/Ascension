package net.zic.ascension.gametest;

import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.CoreDataSources;
import net.zic.ascension.api.ascension.core.component.EcsComponentInstance;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityHolder;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.ascension.core.source.AscensionOriginSourceHelper;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.impl.core.component.DebugRandomDataComponent;

import java.util.List;
import java.util.function.Consumer;

@EventBusSubscriber(modid = AscensionCraft.MOD_ID)
public final class EcsComponentPersistenceGameTests {

    private static final Identifier EMPTY_STRUCTURE = Identifier.withDefaultNamespace("empty");

    public static final DeferredRegister<Consumer<GameTestHelper>> TEST_FUNCTIONS = DeferredRegister
            .create(Registries.TEST_FUNCTION, AscensionCraft.MOD_ID);

    static {
        TEST_FUNCTIONS.register("persistant_root_entity_random_data",
                () -> EcsComponentPersistenceGameTests::persistRootEntityRandomData);
        TEST_FUNCTIONS.register("persistant_evolved_entity_random_data",
                () -> EcsComponentPersistenceGameTests::persistEvolvedEntityRandomData);
        TEST_FUNCTIONS.register("persistant_consumed_parent_random_data_on_devolve",
                () -> EcsComponentPersistenceGameTests::persistConsumedParentRandomDataOnDevolve);
        TEST_FUNCTIONS.register("persistant_non_root_child_random_data",
                () -> EcsComponentPersistenceGameTests::persistNonRootChildRandomData);
        TEST_FUNCTIONS.register("persistant_suspended_root_entity_random_data",
                () -> EcsComponentPersistenceGameTests::persistSuspendedRootEntityRandomData);
        TEST_FUNCTIONS.register("persistant_suspended_non_root_child_random_data",
                () -> EcsComponentPersistenceGameTests::persistSuspendedNonRootChildRandomData);
        TEST_FUNCTIONS.register("persistant_evolved_non_root_child_random_data",
                () -> EcsComponentPersistenceGameTests::persistEvolvedNonRootChildRandomData);
        TEST_FUNCTIONS.register("persistant_multi_generation_random_data_chain",
                () -> EcsComponentPersistenceGameTests::persistMultiGenerationRandomDataChain);
        TEST_FUNCTIONS.register("persist_multi_step_evolution_chain_and_devolve",
                () -> EcsComponentPersistenceGameTests::persistMultiStepEvolutionChainAndDevolve);
        TEST_FUNCTIONS.register("persist_manual_evolution_random_data",
                () -> EcsComponentPersistenceGameTests::persistManualEvolutionRandomData);
        TEST_FUNCTIONS.register("persist_double_save_reload_idempotency",
                () -> EcsComponentPersistenceGameTests::persistDoubleSaveReloadIdempotency);
        TEST_FUNCTIONS.register("persist_shared_child_single_instance_random_data",
                () -> EcsComponentPersistenceGameTests::persistSharedChildSingleInstanceRandomData);
        TEST_FUNCTIONS.register("persist_suspended_evolved_target_and_ancestor",
                () -> EcsComponentPersistenceGameTests::persistSuspendedEvolvedTargetAndAncestor);
        TEST_FUNCTIONS.register("persist_multi_parent_merge_and_devolve",
                () -> EcsComponentPersistenceGameTests::persistMultiParentMergeAndDevolve);
        TEST_FUNCTIONS.register("persist_client_full_and_partial_sync_random_data",
                () -> EcsComponentPersistenceGameTests::persistClientFullAndPartialSyncRandomData);
        TEST_FUNCTIONS.register("persist_offline_condition_invalidation_restores_parent_data",
                () -> EcsComponentPersistenceGameTests::persistOfflineConditionInvalidationRestoresParentData);
        TEST_FUNCTIONS.register("persist_suspended_parent_with_active_child_data",
                () -> EcsComponentPersistenceGameTests::persistSuspendedParentWithActiveChildData);
        TEST_FUNCTIONS.register("persist_full_entity_save_without_id_and_load",
                () -> EcsComponentPersistenceGameTests::persistFullEntitySaveWithoutIdAndLoad);

    }

    @SubscribeEvent
    public static void onRegisterGameTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> env = event.registerEnvironment(testId("ecs_persistence_env"));

        registerFunctionTest(event, env, "persistant_root_entity_random_data");
        registerFunctionTest(event, env, "persistant_evolved_entity_random_data");
        registerFunctionTest(event, env, "persistant_consumed_parent_random_data_on_devolve");
        registerFunctionTest(event, env, "persistant_non_root_child_random_data");
        registerFunctionTest(event, env, "persistant_suspended_root_entity_random_data");
        registerFunctionTest(event, env, "persistant_suspended_non_root_child_random_data");
        registerFunctionTest(event, env, "persistant_evolved_non_root_child_random_data");
        registerFunctionTest(event, env, "persistant_multi_generation_random_data_chain");
        registerFunctionTest(event, env, "persist_multi_step_evolution_chain_and_devolve");
        registerFunctionTest(event, env, "persist_manual_evolution_random_data");
        registerFunctionTest(event, env, "persist_double_save_reload_idempotency");
        registerFunctionTest(event, env, "persist_shared_child_single_instance_random_data");
        registerFunctionTest(event, env, "persist_suspended_evolved_target_and_ancestor");
        registerFunctionTest(event, env, "persist_multi_parent_merge_and_devolve");
        registerFunctionTest(event, env, "persist_client_full_and_partial_sync_random_data");
        registerFunctionTest(event, env, "persist_offline_condition_invalidation_restores_parent_data");
        registerFunctionTest(event, env, "persist_suspended_parent_with_active_child_data");
        registerFunctionTest(event, env, "persist_full_entity_save_without_id_and_load");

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

    private static Identifier testId(String path) {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, path);
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "ecs_entities/" + path);
    }

    private static EcsEntityHolder getHolder(OriginSource source) {
        return source.getDataSource(CoreDataSources.ECS_ENTITY_DATA_SOURCE.get());
    }

    private static void assertInvariantsClean(GameTestHelper helper, OriginSource source) {
        EcsEntityHolder holder = getHolder(source);
        helper.assertTrue(holder != null, "OriginSource must have an EcsEntityHolder");
        List<String> errors = holder.verifyInvariants(false);
        helper.assertTrue(
                errors.isEmpty(),
                "Expected clean EcsEntityHolder invariants, but found: " + String.join("; ", errors));
    }

    private static int getDebugValue(EcsEntityInstance instance) {
        EcsComponentInstance<?> comp = instance.getComponentHolder()
                .getComponent(DebugRandomDataComponent.getIdentifier());
        if (comp == null || !(comp.getData() instanceof DebugRandomDataComponent.Data data)) {
            throw new AssertionError("Missing DebugRandomDataComponent on " + instance.getEcsEntityId());
        }
        return data.getValue();
    }

    private static void setDebugValue(EcsEntityInstance instance, int value) {
        EcsComponentInstance<?> comp = instance.getComponentHolder()
                .getComponent(DebugRandomDataComponent.getIdentifier());
        if (comp == null || !(comp.getData() instanceof DebugRandomDataComponent.Data data)) {
            throw new AssertionError("Missing DebugRandomDataComponent on " + instance.getEcsEntityId());
        }
        data.setValue(value);
    }

    private static OriginSource spawnTestSubject(GameTestHelper helper) {
        net.minecraft.world.entity.monster.zombie.Zombie subject = helper.spawnWithNoFreeWill(
                net.minecraft.world.entity.EntityType.ZOMBIE, 1, 2, 1);
        OriginSource source = AscensionOriginSourceHelper.getEntitySource(subject);
        helper.assertTrue(source != null, "Subject must have an OriginSource");
        return source;
    }

    private static OriginSource saveAndReload(GameTestHelper helper, OriginSource source) {
        RegistryAccess access = helper.getLevel().registryAccess();
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, access);
        source.writeOriginSourceData(out);
        CompoundTag savedTag = out.buildResult();

        OriginSource reloaded = spawnTestSubject(helper);
        reloaded.loadOriginSourceData(TagValueInput.create(ProblemReporter.DISCARDING, access, savedTag));
        return reloaded;
    }

    public static void persistRootEntityRandomData(GameTestHelper helper) {
        OriginSource source = new OriginSource();
        Identifier rootId = id("test/persistant_root");

        AscensionOriginSourceHelper.addEcsEntity(source, rootId);
        EcsEntityInstance rootInst = getHolder(source).getEcsEntity(rootId);
        helper.assertTrue(rootInst != null, "Root entity should be added");

        int expected = 1337420;
        setDebugValue(rootInst, expected);

        OriginSource reloaded = saveAndReload(helper, source);
        assertInvariantsClean(helper, reloaded);

        EcsEntityInstance reloadedRoot = getHolder(reloaded).getEcsEntity(rootId);
        helper.assertTrue(reloadedRoot != null, "Root entity should survive reload");
        helper.assertTrue(getDebugValue(reloadedRoot) == expected,
                "Root entity DebugRandomDataComponent expected " + expected + ", got " + getDebugValue(reloadedRoot));
        helper.succeed();
    }

    public static void persistEvolvedEntityRandomData(GameTestHelper helper) {
        OriginSource source = new OriginSource();
        Identifier parentId = id("test/persistant_evo_parent");
        Identifier targetId = id("test/persistant_evo_target");
        Identifier condId = id("test/cond_a");

        AscensionOriginSourceHelper.addEcsEntity(source, condId);
        AscensionOriginSourceHelper.addEcsEntity(source, parentId);

        EcsEntityInstance evolvedInst = getHolder(source).getEcsEntity(targetId);
        helper.assertTrue(evolvedInst != null, "Evolved target should be active");

        int expected = 9876543;
        setDebugValue(evolvedInst, expected);

        OriginSource reloaded = saveAndReload(helper, source);
        assertInvariantsClean(helper, reloaded);

        EcsEntityInstance reloadedEvolved = getHolder(reloaded).getEcsEntity(targetId);
        helper.assertTrue(reloadedEvolved != null, "Evolved target should survive reload");
        helper.assertTrue(getDebugValue(reloadedEvolved) == expected,
                "Evolved entity DebugRandomDataComponent expected " + expected + ", got "
                        + getDebugValue(reloadedEvolved));
        helper.succeed();
    }

    public static void persistConsumedParentRandomDataOnDevolve(GameTestHelper helper) {
        OriginSource source = new OriginSource();
        Identifier parentId = id("test/persistant_evo_parent");
        Identifier targetId = id("test/persistant_evo_target");
        Identifier condId = id("test/cond_a");

        AscensionOriginSourceHelper.addEcsEntity(source, parentId);
        EcsEntityInstance parentInst = getHolder(source).getEcsEntity(parentId);
        helper.assertTrue(parentInst != null, "Parent entity should be added before evolution");

        int expectedParentValue = 424242;
        setDebugValue(parentInst, expectedParentValue);

        AscensionOriginSourceHelper.addEcsEntity(source, condId);
        helper.assertTrue(getHolder(source).hasEcsEntity(targetId), "Target should form after cond_a");
        helper.assertTrue(getHolder(source).hadEcsEntity(parentId), "Parent should be in unwoundArchive");

        OriginSource reloaded = saveAndReload(helper, source);
        assertInvariantsClean(helper, reloaded);
        helper.assertTrue(getHolder(reloaded).hasEcsEntity(targetId), "Target should remain active after reload");

        AscensionOriginSourceHelper.removeEcsEntityFinal(reloaded, condId);
        assertInvariantsClean(helper, reloaded);

        EcsEntityInstance restoredParent = getHolder(reloaded).getEcsEntity(parentId);
        helper.assertTrue(restoredParent != null, "Consumed parent should restore on devolution after reload");
        helper.assertTrue(getDebugValue(restoredParent) == expectedParentValue,
                "Restored parent DebugRandomDataComponent expected " + expectedParentValue + ", got "
                        + getDebugValue(restoredParent));
        helper.succeed();
    }

    public static void persistNonRootChildRandomData(GameTestHelper helper) {
        OriginSource source = new OriginSource();
        Identifier parentId = id("test/persistant_child_granter");
        Identifier childId = id("test/persistant_leaf_child");

        AscensionOriginSourceHelper.addEcsEntity(source, parentId);
        EcsEntityInstance childInst = getHolder(source).getEcsEntity(childId);
        helper.assertTrue(childInst != null, "Non-root child entity should be granted");

        int expectedChildValue = 777888;
        setDebugValue(childInst, expectedChildValue);

        OriginSource reloaded = saveAndReload(helper, source);
        assertInvariantsClean(helper, reloaded);

        EcsEntityInstance reloadedChild = getHolder(reloaded).getEcsEntity(childId);
        helper.assertTrue(reloadedChild != null, "Non-root child entity should re-expand on reload");
        helper.assertTrue(getDebugValue(reloadedChild) == expectedChildValue,
                "Non-root child DebugRandomDataComponent expected " + expectedChildValue + ", got "
                        + getDebugValue(reloadedChild));
        helper.succeed();
    }

    public static void persistSuspendedRootEntityRandomData(GameTestHelper helper) {
        OriginSource source = new OriginSource();
        Identifier reqRootId = id("test/persistant_req_root");
        Identifier condId = id("test/cond_a");

        AscensionOriginSourceHelper.addEcsEntity(source, condId);
        AscensionOriginSourceHelper.addEcsEntity(source, reqRootId);

        EcsEntityInstance activeRoot = getHolder(source).getEcsEntity(reqRootId);
        helper.assertTrue(activeRoot != null, "Requirement root entity should be active when cond_a present");

        int expectedSuspendedValue = 555111;
        setDebugValue(activeRoot, expectedSuspendedValue);

        AscensionOriginSourceHelper.removeEcsEntityFinal(source, condId);
        helper.assertTrue(getHolder(source).isSuspended(reqRootId), "Root entity should be suspended");

        OriginSource reloaded = saveAndReload(helper, source);
        assertInvariantsClean(helper, reloaded);
        helper.assertTrue(getHolder(reloaded).isSuspended(reqRootId),
                "Root entity should remain suspended after reload");

        AscensionOriginSourceHelper.addEcsEntity(reloaded, condId);
        assertInvariantsClean(helper, reloaded);

        EcsEntityInstance unsuspendedRoot = getHolder(reloaded).getEcsEntity(reqRootId);
        helper.assertTrue(unsuspendedRoot != null, "Root entity should unsuspend when cond_a returns");
        helper.assertTrue(getDebugValue(unsuspendedRoot) == expectedSuspendedValue,
                "Suspended root DebugRandomDataComponent expected " + expectedSuspendedValue + ", got "
                        + getDebugValue(unsuspendedRoot));
        helper.succeed();
    }

    public static void persistSuspendedNonRootChildRandomData(GameTestHelper helper) {
        OriginSource source = new OriginSource();
        Identifier parentId = id("test/persistant_gated_child_granter");
        Identifier gatedChildId = id("test/persistant_req_child");
        Identifier condId = id("test/cond_a");

        AscensionOriginSourceHelper.addEcsEntity(source, condId);
        AscensionOriginSourceHelper.addEcsEntity(source, parentId);

        EcsEntityInstance activeChild = getHolder(source).getEcsEntity(gatedChildId);
        helper.assertTrue(activeChild != null, "Gated non-root child should be active when cond_a present");

        int expectedChildValue = 314159;
        setDebugValue(activeChild, expectedChildValue);

        AscensionOriginSourceHelper.removeEcsEntityFinal(source, condId);
        helper.assertTrue(getHolder(source).hasEcsEntity(parentId), "Parent should remain active");
        helper.assertTrue(getHolder(source).isSuspended(gatedChildId), "Non-root child should be suspended");

        OriginSource reloaded = saveAndReload(helper, source);
        assertInvariantsClean(helper, reloaded);
        helper.assertTrue(getHolder(reloaded).hasEcsEntity(parentId), "Parent should remain active after reload");
        helper.assertTrue(getHolder(reloaded).isSuspended(gatedChildId),
                "Non-root child should remain suspended after reload");

        AscensionOriginSourceHelper.addEcsEntity(reloaded, condId);
        assertInvariantsClean(helper, reloaded);

        EcsEntityInstance unsuspendedChild = getHolder(reloaded).getEcsEntity(gatedChildId);
        helper.assertTrue(unsuspendedChild != null, "Suspended non-root child should unsuspend");
        helper.assertTrue(getDebugValue(unsuspendedChild) == expectedChildValue,
                "Suspended non-root child DebugRandomDataComponent expected " + expectedChildValue + ", got "
                        + getDebugValue(unsuspendedChild));
        helper.succeed();
    }

    public static void persistEvolvedNonRootChildRandomData(GameTestHelper helper) {
        OriginSource source = new OriginSource();
        Identifier rootGranterId = id("test/persistant_evo_child_granter");
        Identifier baseChildId = id("test/persistant_child_evo_base");
        Identifier evolvedChildId = id("test/persistant_child_evo_target");
        Identifier condId = id("test/cond_a");

        AscensionOriginSourceHelper.addEcsEntity(source, condId);
        AscensionOriginSourceHelper.addEcsEntity(source, rootGranterId);

        EcsEntityInstance evolvedChild = getHolder(source).getEcsEntity(evolvedChildId);
        helper.assertTrue(evolvedChild != null, "Non-root child should evolve into target");
        helper.assertTrue(getHolder(source).hadEcsEntity(baseChildId), "Base non-root child should be archived");

        int expectedEvolvedChildValue = 271828;
        setDebugValue(evolvedChild, expectedEvolvedChildValue);

        OriginSource reloaded = saveAndReload(helper, source);
        assertInvariantsClean(helper, reloaded);

        EcsEntityInstance reloadedEvolvedChild = getHolder(reloaded).getEcsEntity(evolvedChildId);
        helper.assertTrue(reloadedEvolvedChild != null, "Evolved non-root child should survive reload");
        helper.assertTrue(getDebugValue(reloadedEvolvedChild) == expectedEvolvedChildValue,
                "Evolved non-root child DebugRandomDataComponent expected " + expectedEvolvedChildValue + ", got "
                        + getDebugValue(reloadedEvolvedChild));
        helper.succeed();
    }

    public static void persistMultiGenerationRandomDataChain(GameTestHelper helper) {
        OriginSource source = new OriginSource();
        Identifier rootId = id("test/persistant_chain_root");
        Identifier childId = id("test/persistant_chain_child");
        Identifier grandchildId = id("test/persistant_chain_grandchild");

        AscensionOriginSourceHelper.addEcsEntity(source, rootId);

        EcsEntityInstance root = getHolder(source).getEcsEntity(rootId);
        EcsEntityInstance child = getHolder(source).getEcsEntity(childId);
        EcsEntityInstance grandchild = getHolder(source).getEcsEntity(grandchildId);

        helper.assertTrue(root != null && child != null && grandchild != null,
                "Root, child, and grandchild should all be present");

        setDebugValue(root, 1001);
        setDebugValue(child, 2002);
        setDebugValue(grandchild, 3003);

        OriginSource reloaded = saveAndReload(helper, source);
        assertInvariantsClean(helper, reloaded);

        helper.assertTrue(getDebugValue(getHolder(reloaded).getEcsEntity(rootId)) == 1001,
                "Root value mismatch after reload");
        helper.assertTrue(getDebugValue(getHolder(reloaded).getEcsEntity(childId)) == 2002,
                "Child value mismatch after reload");
        helper.assertTrue(getDebugValue(getHolder(reloaded).getEcsEntity(grandchildId)) == 3003,
                "Grandchild value mismatch after reload");
        helper.succeed();
    }

    public static void persistManualEvolutionRandomData(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier manualParent = id("test/persistant_manual_parent");
        Identifier manualTarget = id("test/persistant_manual_target");

        AscensionOriginSourceHelper.addEcsEntity(source, manualParent);
        setDebugValue(getHolder(source).getEcsEntity(manualParent), 4444);

        boolean evolved = AscensionOriginSourceHelper.triggerManualEvolution(source, manualParent);
        helper.assertTrue(evolved, "Manual evolution should succeed");

        EcsEntityInstance targetInst = getHolder(source).getEcsEntity(manualTarget);
        helper.assertTrue(targetInst != null, "Manual target should be active");
        setDebugValue(targetInst, 5555);

        OriginSource reloaded = saveAndReload(helper, source);
        assertInvariantsClean(helper, reloaded);

        EcsEntityInstance reloadedTarget = getHolder(reloaded).getEcsEntity(manualTarget);
        helper.assertTrue(reloadedTarget != null, "Manual target should replay unconditionally on reload");
        helper.assertTrue(getDebugValue(reloadedTarget) == 5555,
                "Manual target DebugRandomDataComponent should persist across reload");
        helper.succeed();
    }

    public static void persistDoubleSaveReloadIdempotency(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier granterId = id("test/persistant_child_granter");
        Identifier childId = id("test/persistant_leaf_child");
        Identifier reqRootId = id("test/persistant_req_root");
        Identifier condId = id("test/cond_a");

        AscensionOriginSourceHelper.addEcsEntity(source, condId);
        AscensionOriginSourceHelper.addEcsEntity(source, granterId);
        AscensionOriginSourceHelper.addEcsEntity(source, reqRootId);

        setDebugValue(getHolder(source).getEcsEntity(childId), 6666);
        setDebugValue(getHolder(source).getEcsEntity(reqRootId), 7777);

        // Suspend reqRootId before first save
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, condId);

        // Round 1: save & reload
        OriginSource reload1 = saveAndReload(helper, source);
        assertInvariantsClean(helper, reload1);

        // Round 2: immediately save & reload again without touching data
        OriginSource reload2 = saveAndReload(helper, reload1);
        assertInvariantsClean(helper, reload2);

        helper.assertTrue(getDebugValue(getHolder(reload2).getEcsEntity(childId)) == 6666,
                "Non-root child value must survive back-to-back save/reloads");

        AscensionOriginSourceHelper.addEcsEntity(reload2, condId);
        helper.assertTrue(getDebugValue(getHolder(reload2).getEcsEntity(reqRootId)) == 7777,
                "Suspended root value must survive back-to-back save/reloads");
        helper.succeed();
    }

    public static void persistSharedChildSingleInstanceRandomData(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier p1 = id("test/persistant_shared_p1");
        Identifier p2 = id("test/persistant_shared_p2");
        Identifier sharedChild = id("test/persistant_leaf_child");

        AscensionOriginSourceHelper.addEcsEntity(source, p1);
        AscensionOriginSourceHelper.addEcsEntity(source, p2);

        EcsEntityInstance childInst = getHolder(source).getEcsEntity(sharedChild);
        helper.assertTrue(childInst != null, "Shared child should exist");
        setDebugValue(childInst, 8888);

        OriginSource reloaded = saveAndReload(helper, source);
        assertInvariantsClean(helper, reloaded);

        EcsEntityInstance reloadedChild = getHolder(reloaded).getEcsEntity(sharedChild);
        helper.assertTrue(reloadedChild != null, "Shared child should exist after reload");
        helper.assertTrue(getDebugValue(reloadedChild) == 8888,
                "Shared child value must not be overwritten when second co-parent re-evaluates on reload");
        helper.succeed();
    }

    public static void persistSuspendedEvolvedTargetAndAncestor(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier baseA = id("test/persistant_susp_evo_a");
        Identifier targetB = id("test/persistant_susp_evo_b");
        Identifier condA = id("test/cond_a");
        Identifier condB = id("test/cond_b");

        // cond_a triggers evolution A -> B; cond_b satisfies B's own
        // RequirementComponent
        AscensionOriginSourceHelper.addEcsEntity(source, condB);
        AscensionOriginSourceHelper.addEcsEntity(source, baseA);
        setDebugValue(getHolder(source).getEcsEntity(baseA), 9191);

        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        EcsEntityInstance instB = getHolder(source).getEcsEntity(targetB);
        helper.assertTrue(instB != null, "Evolved target B should be active");
        setDebugValue(instB, 9292);

        // Remove cond_b -> B suspends (B in suspendedArchive, A in unwoundArchive)
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, condB);
        helper.assertTrue(getHolder(source).isSuspended(targetB), "Evolved target B should be suspended");

        OriginSource reloaded = saveAndReload(helper, source);
        assertInvariantsClean(helper, reloaded);
        helper.assertTrue(getHolder(reloaded).isSuspended(targetB), "Evolved target B should stay suspended on reload");

        // Restore cond_b -> B unsuspends with saved value 9292
        AscensionOriginSourceHelper.addEcsEntity(reloaded, condB);
        EcsEntityInstance unsuspendedB = getHolder(reloaded).getEcsEntity(targetB);
        helper.assertTrue(unsuspendedB != null, "B should unsuspend");
        helper.assertTrue(getDebugValue(unsuspendedB) == 9292,
                "Suspended evolved target B should preserve its component value across reload");

        // Remove cond_a -> B devolves back to A with saved value 9191
        AscensionOriginSourceHelper.removeEcsEntityFinal(reloaded, condA);
        EcsEntityInstance devolvedA = getHolder(reloaded).getEcsEntity(baseA);
        helper.assertTrue(devolvedA != null, "Ancestor A should restore on devolution");
        helper.assertTrue(getDebugValue(devolvedA) == 9191,
                "Unwound ancestor A should preserve its component value across reload");
        helper.succeed();
    }

    public static void persistMultiStepEvolutionChainAndDevolve(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier stepA = id("test/persistant_evo_chain_a");
        Identifier stepB = id("test/persistant_evo_chain_b");
        Identifier stepC = id("test/persistant_evo_chain_c");
        Identifier condA = id("test/cond_a");
        Identifier condB = id("test/cond_b");

        AscensionOriginSourceHelper.addEcsEntity(source, stepA);
        setDebugValue(getHolder(source).getEcsEntity(stepA), 1111);

        // A -> B
        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        EcsEntityInstance instB = getHolder(source).getEcsEntity(stepB);
        helper.assertTrue(instB != null, "Step B should form");
        setDebugValue(instB, 2222);

        // B -> C
        AscensionOriginSourceHelper.addEcsEntity(source, condB);
        EcsEntityInstance instC = getHolder(source).getEcsEntity(stepC);
        helper.assertTrue(instC != null, "Step C should form");
        setDebugValue(instC, 3333);

        // Save & reload at C
        OriginSource reloaded = saveAndReload(helper, source);
        assertInvariantsClean(helper, reloaded);
        helper.assertTrue(getDebugValue(getHolder(reloaded).getEcsEntity(stepC)) == 3333,
                "Step C value should persist across reload");

        // Devolve C -> B
        AscensionOriginSourceHelper.removeEcsEntityFinal(reloaded, condB);
        assertInvariantsClean(helper, reloaded);
        helper.assertTrue(getDebugValue(getHolder(reloaded).getEcsEntity(stepB)) == 2222,
                "Intermediate Step B value should persist in unwoundArchive across reload");

        // Devolve B -> A
        AscensionOriginSourceHelper.removeEcsEntityFinal(reloaded, condA);
        assertInvariantsClean(helper, reloaded);
        helper.assertTrue(getDebugValue(getHolder(reloaded).getEcsEntity(stepA)) == 1111,
                "Root Step A value should persist across reload");
        helper.succeed();
    }

    public static void persistMultiParentMergeAndDevolve(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier p1 = id("test/persistant_merge_p1");
        Identifier p2 = id("test/persistant_merge_p2");
        Identifier merged = id("test/persistant_merge_target");
        Identifier condA = id("test/cond_a");

        AscensionOriginSourceHelper.addEcsEntity(source, p1);
        AscensionOriginSourceHelper.addEcsEntity(source, p2);
        setDebugValue(getHolder(source).getEcsEntity(p1), 10101);
        setDebugValue(getHolder(source).getEcsEntity(p2), 20202);

        // Trigger merge P1 + P2 -> M
        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        EcsEntityInstance mergedInst = getHolder(source).getEcsEntity(merged);
        helper.assertTrue(mergedInst != null, "Merged entity M should form");
        setDebugValue(mergedInst, 30303);

        OriginSource reloaded = saveAndReload(helper, source);
        assertInvariantsClean(helper, reloaded);
        helper.assertTrue(getDebugValue(getHolder(reloaded).getEcsEntity(merged)) == 30303,
                "Merged target M should preserve its component value across reload");

        // Devolve M -> P1 + P2
        AscensionOriginSourceHelper.removeEcsEntityFinal(reloaded, condA);
        assertInvariantsClean(helper, reloaded);

        EcsEntityInstance restoredP1 = getHolder(reloaded).getEcsEntity(p1);
        EcsEntityInstance restoredP2 = getHolder(reloaded).getEcsEntity(p2);
        helper.assertTrue(restoredP1 != null && restoredP2 != null, "Both consumed parents should restore");
        helper.assertTrue(getDebugValue(restoredP1) == 10101,
                "Consumed parent P1 should preserve its pre-merge component value across reload");
        helper.assertTrue(getDebugValue(restoredP2) == 20202,
                "Consumed parent P2 should preserve its pre-merge component value across reload");
        helper.succeed();
    }

    private static void syncPatch(
            net.zic.ascension.api.rpg_engine.source.OriginSourcePatch patch,
            OriginSource clientTarget,
            RegistryAccess access,
            boolean fullPatch) {
        if (patch == null) {
            return;
        }
        io.netty.buffer.ByteBuf buf = io.netty.buffer.Unpooled.buffer();
        try {
            if (fullPatch) {
                net.zic.ascension.api.rpg_engine.source.OriginSourcePatch.fullEncode(patch, buf, access);
            } else {
                net.zic.ascension.api.rpg_engine.source.OriginSourcePatch.encodePatch(patch, buf, access);
            }
            clientTarget.applyPatch(buf);
        } finally {
            buf.release();
        }
    }

    public static void persistClientFullAndPartialSyncRandomData(GameTestHelper helper) {
        OriginSource serverSource = spawnTestSubject(helper);
        OriginSource clientSource = new OriginSource();
        RegistryAccess access = helper.getLevel().registryAccess();

        Identifier rootId = id("test/persistant_root");
        AscensionOriginSourceHelper.addEcsEntity(serverSource, rootId);
        EcsEntityInstance serverInst = getHolder(serverSource).getEcsEntity(rootId);
        setDebugValue(serverInst, 424242);

        // 1. Full sync server -> client
        serverSource.startProcess("persist_sync_full");
        try {
            syncPatch(serverSource.resolveFullPatch(), clientSource, access, true);
        } finally {
            serverSource.resolveProcess("persist_sync_full");
        }

        EcsEntityInstance clientInst = getHolder(clientSource).getEcsEntity(rootId);
        helper.assertTrue(clientInst != null, "Client should receive entity on full sync");
        helper.assertTrue(getDebugValue(clientInst) == 424242,
                "Client should receive persisted component value on full sync");

        // 2. Mutate on server via mutateEcsEntity so dirtyEcsEntities tracks the change
        serverSource.startProcess("persist_sync_partial");
        try {
            getHolder(serverSource).mutateEcsEntity(rootId, inst -> {
                setDebugValue(inst, 999888);
                inst.getComponentHolder().markComponentDirty(DebugRandomDataComponent.getIdentifier());
            });
            serverSource.markDataSourceDirty(CoreDataSources.ECS_ENTITY_DATA_SOURCE.getId());
            syncPatch(serverSource.resolvePatch(), clientSource, access, false);
        } finally {
            serverSource.resolveProcess("persist_sync_partial");
        }

        helper.assertTrue(getDebugValue(getHolder(clientSource).getEcsEntity(rootId)) == 999888,
                "Client should receive updated component value on partial patch sync");
        helper.succeed();
    }

    public static void persistOfflineConditionInvalidationRestoresParentData(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier parentId = id("test/persistant_evo_parent");
        Identifier targetId = id("test/persistant_evo_target");
        Identifier condId = id("test/cond_a");

        AscensionOriginSourceHelper.addEcsEntity(source, parentId);
        setDebugValue(getHolder(source).getEcsEntity(parentId), 717171);

        // Evolve parent -> target
        AscensionOriginSourceHelper.addEcsEntity(source, condId);
        helper.assertTrue(getHolder(source).hasEcsEntity(targetId), "Target should be active before save");

        // Serialize, then strip cond_a from saved NBT to simulate offline condition
        // loss
        RegistryAccess access = helper.getLevel().registryAccess();
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, access);
        source.writeOriginSourceData(out);
        CompoundTag savedTag = out.buildResult();

        for (var entry : savedTag.getListOrEmpty("data_sources")) {
            if (entry instanceof CompoundTag dsEntry
                    && CoreDataSources.ECS_ENTITY_DATA_SOURCE.getId().toString()
                            .equals(dsEntry.getStringOr("source_id", ""))) {
                CompoundTag data = dsEntry.getCompoundOrEmpty("data");
                var entitiesList = data.getListOrEmpty("ecsEntities");
                entitiesList.removeIf(tag -> tag instanceof CompoundTag entityTag
                        && condId.toString().equals(entityTag.getStringOr("id", "")));
            }
        }

        OriginSource reloaded = spawnTestSubject(helper);
        reloaded.loadOriginSourceData(TagValueInput.create(ProblemReporter.DISCARDING, access, savedTag));
        assertInvariantsClean(helper, reloaded);

        helper.assertFalse(getHolder(reloaded).hasEcsEntity(targetId),
                "Target should not replay when cond_a was lost offline");
        EcsEntityInstance unwoundParent = getHolder(reloaded).getEcsEntity(parentId);
        helper.assertTrue(unwoundParent != null, "Parent should remain active when evolution fails to replay");
        helper.assertTrue(getDebugValue(unwoundParent) == 717171,
                "Parent should preserve its pre-evolution component value when offline condition is invalidated");
        helper.succeed();
    }

    public static void persistSuspendedParentWithActiveChildData(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier gatedParent = id("test/persistant_req_parent_with_child");
        Identifier leafChild = id("test/persistant_leaf_child");
        Identifier condA = id("test/cond_a");

        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        AscensionOriginSourceHelper.addEcsEntity(source, gatedParent);

        EcsEntityInstance parentInst = getHolder(source).getEcsEntity(gatedParent);
        helper.assertTrue(parentInst != null && getHolder(source).hasEcsEntity(leafChild),
                "Gated parent and granted child should both be active");
        setDebugValue(parentInst, 818181);

        // Suspend parent (revokes child)
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, condA);
        helper.assertTrue(getHolder(source).isSuspended(gatedParent), "Parent should be suspended");
        helper.assertFalse(getHolder(source).hasEcsEntity(leafChild), "Child should be revoked");

        OriginSource reloaded = saveAndReload(helper, source);
        assertInvariantsClean(helper, reloaded);
        helper.assertTrue(getHolder(reloaded).isSuspended(gatedParent), "Parent should stay suspended after reload");

        // Unsuspend parent -> restores saved value 818181 and re-expands child
        AscensionOriginSourceHelper.addEcsEntity(reloaded, condA);
        assertInvariantsClean(helper, reloaded);

        EcsEntityInstance unsuspendedParent = getHolder(reloaded).getEcsEntity(gatedParent);
        helper.assertTrue(unsuspendedParent != null, "Parent should unsuspend");
        helper.assertTrue(getDebugValue(unsuspendedParent) == 818181,
                "Suspended parent with child should preserve its component value across reload");
        helper.assertTrue(getHolder(reloaded).hasEcsEntity(leafChild),
                "Child should re-expand cleanly after parent unsuspends post-reload");
        helper.succeed();
    }

    public static void persistFullEntitySaveWithoutIdAndLoad(GameTestHelper helper) {
        net.minecraft.world.entity.monster.zombie.Zombie original = helper.spawnWithNoFreeWill(
                net.minecraft.world.entity.EntityType.ZOMBIE, 1, 2, 1);
        OriginSource originalSource = AscensionOriginSourceHelper.getEntitySource(original);
        helper.assertTrue(originalSource != null, "Original entity must have an OriginSource");

        Identifier granterId = id("test/persistant_child_granter");
        Identifier childId = id("test/persistant_leaf_child");

        AscensionOriginSourceHelper.addEcsEntity(originalSource, granterId);
        setDebugValue(getHolder(originalSource).getEcsEntity(granterId), 123456);
        setDebugValue(getHolder(originalSource).getEcsEntity(childId), 654321);

        // Serialize the full Minecraft Zombie entity using Entity.save
        RegistryAccess access = helper.getLevel().registryAccess();
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, access);
        original.save(out);
        CompoundTag entityTag = out.buildResult();

        // Remove original so there is no UUID collision when adding the reloaded entity
        // to the level
        original.discard();

        net.minecraft.world.entity.Entity reloadedEntity = net.minecraft.world.entity.EntityType.loadEntityRecursive(
                entityTag,
                helper.getLevel(),
                net.minecraft.world.entity.EntitySpawnReason.LOAD,
                e -> e);
        helper.assertTrue(reloadedEntity instanceof net.minecraft.world.entity.LivingEntity,
                "EntityType.loadEntityRecursive must recreate the LivingEntity");

        helper.getLevel().addFreshEntity(reloadedEntity);

        OriginSource loadedSource = AscensionOriginSourceHelper.getEntitySource(
                (net.minecraft.world.entity.LivingEntity) reloadedEntity);
        helper.assertTrue(loadedSource != null, "Loaded entity must have an OriginSource");
        assertInvariantsClean(helper, loadedSource);

        EcsEntityInstance loadedGranter = getHolder(loadedSource).getEcsEntity(granterId);
        EcsEntityInstance loadedChild = getHolder(loadedSource).getEcsEntity(childId);
        helper.assertTrue(loadedGranter != null && loadedChild != null,
                "Full entity load must restore both root granter and non-root child");
        helper.assertTrue(getDebugValue(loadedGranter) == 123456,
                "Root entity DebugRandomDataComponent must persist across full entity save/load");
        helper.assertTrue(getDebugValue(loadedChild) == 654321,
                "Non-root child DebugRandomDataComponent must persist across full entity save/load");
        helper.succeed();
    }
}
