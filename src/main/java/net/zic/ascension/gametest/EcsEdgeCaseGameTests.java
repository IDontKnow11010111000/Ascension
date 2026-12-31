package net.zic.ascension.gametest;

import net.zic.ascension.api.ascension.core.path.PathInstance;
import net.zic.ascension.api.ascension.core.path.realm.Realm;
import io.netty.buffer.Unpooled;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.zic.ascension.api.rpg_engine.source.OriginSourcePatch;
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
import net.zic.zenithlib.common.ZenithAttachments;
import net.zic.zenithlib.stats.Stat;
import net.zic.zenithlib.stats.ZenithStatHelper;

import java.util.List;
import java.util.function.Consumer;

@EventBusSubscriber(modid = AscensionCraft.MOD_ID)
public final class EcsEdgeCaseGameTests {

    private static final Identifier EMPTY_STRUCTURE = Identifier.withDefaultNamespace("empty");
    private static final Identifier SPIRIT_STAT = Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "spirit");

    private static final Identifier ESSENCE_PATH = Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID,
            "foundation/essence");

    public static final DeferredRegister<Consumer<GameTestHelper>> TEST_FUNCTIONS = DeferredRegister
            .create(Registries.TEST_FUNCTION, AscensionCraft.MOD_ID);

    static {
        TEST_FUNCTIONS.register("cyclic_evolution_and_inheritance_guard",
                () -> EcsEdgeCaseGameTests::cyclicEvolutionAndInheritanceGuard);
        TEST_FUNCTIONS.register("required_entity_and_sister_visibility",
                () -> EcsEdgeCaseGameTests::requiredEntityAndSisterVisibility);
        TEST_FUNCTIONS.register("manual_evolution_blocked_while_suspended",
                () -> EcsEdgeCaseGameTests::manualEvolutionBlockedWhileSuspended);
        TEST_FUNCTIONS.register("grandchild_cascade_on_parent_suspension",
                () -> EcsEdgeCaseGameTests::grandchildCascadeOnParentSuspension);
        TEST_FUNCTIONS.register("child_evolution_unwind_on_parent_suspension",
                () -> EcsEdgeCaseGameTests::childEvolutionUnwindOnParentSuspension);
        TEST_FUNCTIONS.register("full_clear_for_load_resets_all_buckets",
                () -> EcsEdgeCaseGameTests::fullClearForLoadResetsAllBuckets);
        TEST_FUNCTIONS.register("offline_ancestor_requirement_loss_suspends_on_load",
                () -> EcsEdgeCaseGameTests::offlineAncestorRequirementLossSuspendsOnLoad);
        TEST_FUNCTIONS.register("client_patch_sync_suspend_unsuspend",
                () -> EcsEdgeCaseGameTests::clientPatchSyncSuspendUnsuspend);
        TEST_FUNCTIONS.register("coparent_keeps_shared_child_when_gated_parent_suspends",
                () -> EcsEdgeCaseGameTests::coparentKeepsSharedChildWhenGatedParentSuspends);
        TEST_FUNCTIONS.register("stat_growth_resets_and_recalculates_across_suspension",
                () -> EcsEdgeCaseGameTests::statGrowthResetsAndRecalculatesAcrossSuspension);
        TEST_FUNCTIONS.register("save_load_stat_growth_with_requirement",
                () -> EcsEdgeCaseGameTests::saveLoadStatGrowthWithRequirement);
        TEST_FUNCTIONS.register("cultivation_bridge_drives_requirement_suspension",
                () -> EcsEdgeCaseGameTests::cultivationBridgeDrivesRequirementSuspension);

    }

    @SubscribeEvent
    public static void onRegisterGameTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> env = event.registerEnvironment(testId("ecs_edge_cases_env"));

        registerFunctionTest(event, env, "cyclic_evolution_and_inheritance_guard");
        registerFunctionTest(event, env, "required_entity_and_sister_visibility");
        registerFunctionTest(event, env, "manual_evolution_blocked_while_suspended");
        registerFunctionTest(event, env, "grandchild_cascade_on_parent_suspension");
        registerFunctionTest(event, env, "child_evolution_unwind_on_parent_suspension");
        registerFunctionTest(event, env, "full_clear_for_load_resets_all_buckets");
        registerFunctionTest(event, env, "offline_ancestor_requirement_loss_suspends_on_load");
        registerFunctionTest(event, env, "client_patch_sync_suspend_unsuspend");
        registerFunctionTest(event, env, "coparent_keeps_shared_child_when_gated_parent_suspends");
        registerFunctionTest(event, env, "stat_growth_resets_and_recalculates_across_suspension");
        registerFunctionTest(event, env, "save_load_stat_growth_with_requirement");
        registerFunctionTest(event, env, "cultivation_bridge_drives_requirement_suspension");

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

    private static OriginSource spawnTestSubject(GameTestHelper helper) {
        Zombie subject = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 2, 1);
        OriginSource source = AscensionOriginSourceHelper.getEntitySource(subject);
        helper.assertTrue(source != null, "Subject must have an OriginSource");
        return source;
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

    private static double getStatValue(Zombie subject, Stat targetStat) {
        return subject.getData(ZenithAttachments.STAT_HOLDER).getStat(targetStat);
    }

    private static void assertApprox(GameTestHelper helper, double actual, double expected, String label) {
        double diff = Math.abs(actual - expected);
        boolean ok = diff <= 1e-9 || diff <= 1e-7 * Math.max(Math.abs(actual), Math.abs(expected));
        helper.assertTrue(ok, label + ": expected " + expected + " but got " + actual);
    }

    // ── 2. Cyclic Evolution / Inheritance Termination Guard (cycle_2) ──────────

    public static void cyclicEvolutionAndInheritanceGuard(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier cycle2 = id("test/cycle_2");

        // Adding cycle_2 (whose abstract cycle_base had cyclic inheritance/evolution)
        // must terminate cleanly without StackOverflowError or infinite loop
        AscensionOriginSourceHelper.addEcsEntity(source, cycle2);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, cycle2),
                "cycle_2 loaded and added safely");

        assertInvariantsClean(helper, source);
        helper.succeed();
    }

    // ── 3. Required Entity + SisterEntityPredicate Co-Parent (arch_a + arch_b) ─

    public static void requiredEntityAndSisterVisibility(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier archA = id("test/arch_a");
        Identifier archB = id("test/arch_b");
        Identifier archC = id("test/arch_c");

        // Adding arch_a alone must not evolve (arch_b missing)
        AscensionOriginSourceHelper.addEcsEntity(source, archA);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, archA), "arch_a waits for arch_b");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, archC), "arch_c not formed yet");

        // Adding arch_b satisfies both required_entities and SisterEntity(arch_b) ->
        // evolves to arch_c
        AscensionOriginSourceHelper.addEcsEntity(source, archB);
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, archA), "arch_a consumed");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, archB), "arch_b consumed");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, archC), "arch_c formed");
        assertInvariantsClean(helper, source);
        helper.succeed();
    }

    // ── 4. Manual Evolution Blocked While Suspended ────────────────────────────
    public static void manualEvolutionBlockedWhileSuspended(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier condA = id("test/cond_a");
        Identifier gatedManual = id("test/req_manual_gated");
        Identifier target = id("test/evolved_blank_form");
        // Add while cond_a is missing -> gatedManual is placed in suspendedArchive
        AscensionOriginSourceHelper.addEcsEntity(source, gatedManual);
        helper.assertTrue(getHolder(source).isSuspended(gatedManual), "Entity initially suspended");
        // Attempting manual evolution while suspended must fail safely
        helper.assertFalse(
                AscensionOriginSourceHelper.triggerManualEvolution(source, gatedManual),
                "Suspended entity must not be manually evolvable");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, target),
                "Target must not be created from suspended entity");
        helper.assertTrue(getHolder(source).isSuspended(gatedManual), "Entity remains suspended");
        // Once cond_a is granted and entity unsuspends, manual evolution succeeds
        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, gatedManual), "Entity unsuspended");
        helper.assertTrue(
                AscensionOriginSourceHelper.triggerManualEvolution(source, gatedManual),
                "Manual evolution succeeds once unsuspended");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, target), "Target active");
        assertInvariantsClean(helper, source);
        helper.succeed();
    }

    // ── 5. Grandchild Cascade Revocation & Restoration on Parent Suspension ────
    public static void grandchildCascadeOnParentSuspension(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier condA = id("test/cond_a");
        Identifier root = id("test/req_grandchild_root");
        Identifier midChild = id("test/chain_a_child");
        Identifier leafGrandchild = id("test/chain_grandchild");

        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        AscensionOriginSourceHelper.addEcsEntity(source, root);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, root), "Root active");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, midChild), "Mid-level child granted");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, leafGrandchild), "Leaf grandchild granted");
        // Suspend root -> both child and grandchild must be recursively revoked
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, condA);
        helper.assertTrue(getHolder(source).isSuspended(root), "Root suspended");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, midChild), "Mid-level child revoked");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, leafGrandchild), "Leaf grandchild revoked");
        assertInvariantsClean(helper, source);
        // Unsuspend root -> both child and grandchild re-expand cleanly
        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, root), "Root unsuspended");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, midChild), "Mid-level child restored");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, leafGrandchild), "Leaf grandchild restored");
        assertInvariantsClean(helper, source);
        helper.succeed();
    }

    // ── 6. Child Evolution Unwind When Parent Suspends ─────────────────────────
    public static void childEvolutionUnwindOnParentSuspension(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier condA = id("test/cond_a");
        Identifier condB = id("test/cond_b");
        Identifier root = id("test/req_child_evo_root");
        Identifier childC1 = id("test/child_evo_c1");
        Identifier childC2 = id("test/child_evo_c2");
        // cond_b satisfies root's RequirementComponent; root grants child_evo_c1;
        // cond_a auto-evolves child_evo_c1 -> child_evo_c2
        AscensionOriginSourceHelper.addEcsEntity(source, condB);
        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        AscensionOriginSourceHelper.addEcsEntity(source, root);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, root), "Root active");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, childC1), "child_evo_c1 evolved");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, childC2), "child_evo_c2 active");
        // Remove cond_b -> root suspends -> must unwind child_evo_c2 -> child_evo_c1
        // and strip both
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, condB);
        helper.assertTrue(getHolder(source).isSuspended(root), "Root suspended");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, childC2), "child_evo_c2 stripped");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, childC1), "child_evo_c1 stripped");
        helper.assertTrue(getHolder(source).getEvolutionHistory().isEmpty(), "Child evolution history unwound");
        assertInvariantsClean(helper, source);
        // Restore cond_b -> root unsuspends, grants child_evo_c1, which re-evolves to
        // child_evo_c2 (cond_a still active)
        AscensionOriginSourceHelper.addEcsEntity(source, condB);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, root), "Root unsuspended");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, childC2), "child_evo_c2 re-formed");
        assertInvariantsClean(helper, source);
        helper.succeed();
    }

    // ── 7. Full clearForLoad() Reset Across All State Buckets ──────────────────

    public static void fullClearForLoadResetsAllBuckets(GameTestHelper helper) {
        OriginSource source = new OriginSource();
        Stat spiritStat = ZenithStatHelper.stat(SPIRIT_STAT);
        helper.assertTrue(spiritStat != null, "ascension:spirit stat must exist");
        double baseline = source.getStat(spiritStat);

        Identifier condA = id("test/cond_a");
        Identifier gpA = id("test/gp_a");
        Identifier gpB = id("test/gp_b");
        Identifier suspendedId = id("test/req_save_suspended");
        Identifier statEntity = id("test/passive_stat_bonus");
        Identifier skillGranter = id("test/shared_skill_p1");
        Identifier skillId = Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "castable/test_cast");

        // 1. Populate suspendedArchive
        AscensionOriginSourceHelper.addEcsEntity(source, suspendedId);
        helper.assertTrue(getHolder(source).isSuspended(suspendedId), "Suspended bucket populated");

        // 2. Populate active entities, evolutionHistory/unwoundArchive, stats, and
        // skills
        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        AscensionOriginSourceHelper.addEcsEntity(source, gpA);
        AscensionOriginSourceHelper.addEcsEntity(source, statEntity);
        AscensionOriginSourceHelper.addEcsEntity(source, skillGranter);

        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, gpB), "Evolution bucket populated");
        helper.assertTrue(source.getStat(spiritStat) > baseline, "Stat modifier applied");
        helper.assertTrue(AscensionOriginSourceHelper.hasSkill(source, skillId), "Skill granted");

        // 3. Reload an empty ECS_ENTITY_DATA_SOURCE payload -> triggers full
        // clearForLoad() reset
        RegistryAccess access = helper.getLevel().registryAccess();
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, access);
        source.writeOriginSourceData(out);
        CompoundTag emptyEcsTag = out.buildResult();
        for (var entry : emptyEcsTag.getListOrEmpty("data_sources")) {
            if (entry instanceof CompoundTag dsEntry
                    && CoreDataSources.ECS_ENTITY_DATA_SOURCE.getId().toString()
                            .equals(dsEntry.getStringOr("source_id", ""))) {
                CompoundTag data = dsEntry.getCompoundOrEmpty("data");
                data.getListOrEmpty("ecsEntities").clear();
                data.getListOrEmpty("suspendedEntities").clear();
                data.getListOrEmpty("evolutionHistory").clear();
            }
        }
        source.loadOriginSourceData(TagValueInput.create(ProblemReporter.DISCARDING, access, emptyEcsTag));

        assertInvariantsClean(helper, source);
        EcsEntityHolder holder = getHolder(source);
        helper.assertTrue(holder.getEcsEntities().isEmpty(), "Active entities cleared");
        helper.assertTrue(holder.getSuspendedEntities().isEmpty(), "Suspended archive cleared");
        helper.assertTrue(holder.getEvolutionHistory().isEmpty(), "Evolution history cleared");
        helper.assertFalse(AscensionOriginSourceHelper.hasSkill(source, skillId), "Granted skills cleared");
        assertInvariantsClean(helper, source);

        // Re-adding statEntity after clearForLoad must not double-stack (150.0, not
        // 300.0)
        AscensionOriginSourceHelper.addEcsEntity(source, statEntity);
        assertApprox(helper, source.getStat(spiritStat), 150.0, "No leaked stat modifier after reload");
        assertInvariantsClean(helper, source);
        helper.succeed();
    }

    // ── 8. Offline Ancestor Requirement Loss Suspends on Load ──────────────────
    public static void offlineAncestorRequirementLossSuspendsOnLoad(GameTestHelper helper) {
        OriginSource serverSource = spawnTestSubject(helper);
        RegistryAccess access = helper.getLevel().registryAccess();
        Identifier condA = id("test/cond_a");
        Identifier condB = id("test/cond_b");
        Identifier parentA = id("test/req_evo_reload_parent");
        Identifier targetB = id("test/evolved_blank_form");
        // Evolve req_evo_reload_parent -> evolved_blank_form while cond_a and cond_b
        // are active
        AscensionOriginSourceHelper.addEcsEntity(serverSource, condA);
        AscensionOriginSourceHelper.addEcsEntity(serverSource, condB);
        AscensionOriginSourceHelper.addEcsEntity(serverSource, parentA);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(serverSource, targetB), "A -> B active before save");
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, access);
        serverSource.writeOriginSourceData(out);
        CompoundTag savedTag = out.buildResult();
        // Strip cond_a from saved NBT (simulating offline loss of ancestor's
        // RequirementComponent)
        for (var entry : savedTag.getListOrEmpty("data_sources")) {
            if (entry instanceof CompoundTag dsEntry
                    && CoreDataSources.ECS_ENTITY_DATA_SOURCE.getId().toString()
                            .equals(dsEntry.getStringOr("source_id", ""))) {
                dsEntry.getCompoundOrEmpty("data")
                        .getListOrEmpty("ecsEntities")
                        .removeIf(tag -> tag.toString().contains("cond_a"));
            }
        }
        // Reload into a fresh OriginSource -> evolution must unwind back to parentA and
        // suspend it
        OriginSource reloaded = new OriginSource();
        reloaded.loadOriginSourceData(TagValueInput.create(ProblemReporter.DISCARDING, access, savedTag));
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(reloaded, targetB),
                "evolved_blank_form unwound on load due to ancestor's unmet RequirementComponent");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(reloaded, parentA),
                "req_evo_reload_parent not active while cond_a is missing");
        helper.assertTrue(getHolder(reloaded).isSuspended(parentA),
                "req_evo_reload_parent placed directly into suspendedArchive on load");
        assertInvariantsClean(helper, reloaded);
        // Granting cond_a post-load wakes up parentA and auto-evolves it to targetB
        // (cond_b is still present)
        AscensionOriginSourceHelper.addEcsEntity(reloaded, condA);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(reloaded, targetB),
                "Restoring cond_a unsuspends parentA and re-evolves to targetB");
        assertInvariantsClean(helper, reloaded);
        helper.succeed();
    }

    private static void syncPatch(OriginSourcePatch patch, OriginSource client, RegistryAccess access, boolean full) {
        if (patch == null) {
            return;
        }
        ByteBuf buf = Unpooled.buffer();
        try {
            OriginSourcePatch.encodePatch(patch, buf, access);
            client.applyPatch(buf);
        } finally {
            buf.release();
        }
    }

    // ── 9. Client-Side Patch Sync When Initially Added While Suspended ──────────

    public static void clientPatchSyncSuspendUnsuspend(GameTestHelper helper) {
        OriginSource server = spawnTestSubject(helper);
        OriginSource client = new OriginSource();
        RegistryAccess access = helper.getLevel().registryAccess();

        Identifier condA = id("test/cond_a");
        Identifier gatedId = id("test/req_benefit_entity");

        // 1. Add gated entity while cond_a missing -> suspended on server -> full patch
        // must NOT send it to client
        server.startProcess("sync_init_suspended");
        try {
            AscensionOriginSourceHelper.addEcsEntity(server, gatedId);
            syncPatch(server.resolveFullPatch(), client, access, true);
        } finally {
            server.resolveProcess("sync_init_suspended");
        }
        helper.assertTrue(getHolder(server).isSuspended(gatedId), "Server holds entity in suspendedArchive");
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(client, gatedId),
                "Client does not receive initially suspended entity on full sync");
        helper.assertTrue(getHolder(client).verifyInvariants(true).isEmpty(), "Client invariants clean");

        // 2. Grant cond_a -> server unsuspends gatedId -> partial patch delivers
        // gatedId to client
        server.startProcess("sync_wake_suspended");
        try {
            AscensionOriginSourceHelper.addEcsEntity(server, condA);
            syncPatch(server.resolvePatch(), client, access, false);
        } finally {
            server.resolveProcess("sync_wake_suspended");
        }
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(client, gatedId),
                "Client receives unsuspended entity via partial patch");
        helper.assertTrue(getHolder(client).verifyInvariants(true).isEmpty(),
                "Client invariants clean after unsuspend");

        // 3. Remove cond_a -> server re-suspends gatedId -> partial patch removes
        // gatedId on client
        server.startProcess("sync_resuspend");
        try {
            AscensionOriginSourceHelper.removeEcsEntityFinal(server, condA);
            syncPatch(server.resolvePatch(), client, access, false);
        } finally {
            server.resolveProcess("sync_resuspend");
        }
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(client, gatedId),
                "Client removes entity when re-suspended on server");
        helper.assertTrue(getHolder(client).verifyInvariants(true).isEmpty(),
                "Client invariants clean after re-suspend");
        assertInvariantsClean(helper, server);

        helper.succeed();
    }
    // ── 10. Co-Parent Keeps Shared Child When Gated Parent Suspends ────────────

    public static void coparentKeepsSharedChildWhenGatedParentSuspends(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier condA = id("test/cond_a");
        Identifier gatedParent = id("test/req_shared_p1");
        Identifier unconditionalParent = id("test/shared_p2");
        Identifier sharedChild = id("test/shared_c");

        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        AscensionOriginSourceHelper.addEcsEntity(source, gatedParent);
        AscensionOriginSourceHelper.addEcsEntity(source, unconditionalParent);

        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, sharedChild),
                "Shared child active with both parents");

        // Suspend gatedParent by removing cond_a -> sharedChild must survive under
        // unconditionalParent
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, condA);
        helper.assertTrue(getHolder(source).isSuspended(gatedParent), "Gated parent suspended");
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, sharedChild),
                "Shared child retained by surviving co-parent");
        assertInvariantsClean(helper, source);

        // Remove unconditionalParent -> now sharedChild has no active owners and must
        // be revoked
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, unconditionalParent);
        helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, sharedChild),
                "Shared child revoked once final active parent is removed");
        assertInvariantsClean(helper, source);

        helper.succeed();
    }

    // ── 11. StatGrowthComponent Resets & Recalculates Across Suspension ─────────

    public static void statGrowthResetsAndRecalculatesAcrossSuspension(GameTestHelper helper) {
        Zombie subject = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 2, 1);
        OriginSource source = AscensionOriginSourceHelper.getEntitySource(subject);
        helper.assertTrue(source != null, "Subject must have an OriginSource");

        Stat spiritStat = ZenithStatHelper.stat(SPIRIT_STAT);
        helper.assertTrue(spiritStat != null, "ascension:spirit stat must exist");
        double baseline = getStatValue(subject, spiritStat);

        Identifier condA = id("test/cond_a");
        Identifier condB = id("test/cond_b");
        Identifier gatedGrowth = id("test/req_stat_growth_gated");

        // 1. Grant cond_a (satisfies RequirementComponent) and gatedGrowth (scales +10
        // when cond_b active, else +2)
        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        AscensionOriginSourceHelper.addEcsEntity(source, gatedGrowth);
        double activeLowValue = getStatValue(subject, spiritStat);
        helper.assertTrue(activeLowValue > baseline, "Initial StatGrowth modifier applied");

        // 2. Suspend gatedGrowth by removing cond_a -> stat must drop back to baseline
        AscensionOriginSourceHelper.removeEcsEntityFinal(source, condA);
        helper.assertTrue(getHolder(source).isSuspended(gatedGrowth), "Growth entity suspended");
        assertApprox(helper, getStatValue(subject, spiritStat), baseline,
                "Suspending StatGrowth entity strips modifier completely");

        // 3. Change scaling condition (add cond_b) while suspended -> stat must still
        // stay at baseline
        AscensionOriginSourceHelper.addEcsEntity(source, condB);
        assertApprox(helper, getStatValue(subject, spiritStat), baseline,
                "Mutating scaling input while suspended does not leak stats");

        // 4. Unsuspend by restoring cond_a -> StatGrowth recalculates with cond_b
        // active (+10 scale > activeLowValue)
        AscensionOriginSourceHelper.addEcsEntity(source, condA);
        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, gatedGrowth), "Growth entity unsuspended");
        double activeHighValue = getStatValue(subject, spiritStat);
        helper.assertTrue(activeHighValue > activeLowValue,
                "Unsuspended StatGrowth recalculated with updated scaling input (" + activeLowValue + " -> "
                        + activeHighValue + ")");

        assertInvariantsClean(helper, source);
        helper.succeed();
    }

    // ── 12. Save/Load Round-Trip with Active StatGrowth + RequirementComponent ─

    public static void saveLoadStatGrowthWithRequirement(GameTestHelper helper) {
        OriginSource serverSource = new OriginSource();
        RegistryAccess access = helper.getLevel().registryAccess();
        Stat spiritStat = ZenithStatHelper.stat(SPIRIT_STAT);
        helper.assertTrue(spiritStat != null, "ascension:spirit stat must exist");

        Identifier condA = id("test/cond_a");
        Identifier condB = id("test/cond_b");
        Identifier gatedGrowth = id("test/req_stat_growth_gated");

        AscensionOriginSourceHelper.addEcsEntity(serverSource, condA);
        AscensionOriginSourceHelper.addEcsEntity(serverSource, gatedGrowth);
        double expectedLow = serverSource.getStat(spiritStat);
        helper.assertTrue(expectedLow > 0.0, "Active StatGrowth applied before save");

        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, access);
        serverSource.writeOriginSourceData(out);
        CompoundTag savedTag = out.buildResult();

        OriginSource reloaded = new OriginSource();
        reloaded.loadOriginSourceData(TagValueInput.create(ProblemReporter.DISCARDING, access, savedTag));

        helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(reloaded, gatedGrowth),
                "Gated StatGrowth entity active on reload");
        assertApprox(helper, reloaded.getStat(spiritStat), expectedLow,
                "Reloaded StatGrowth matches saved value without double-stacking");

        // Dynamic scaling still responds post-load when cond_b is added
        AscensionOriginSourceHelper.addEcsEntity(reloaded, condB);
        helper.assertTrue(reloaded.getStat(spiritStat) > expectedLow,
                "Reloaded StatGrowth dynamically updates when scaling input changes");
        assertInvariantsClean(helper, reloaded);

        helper.succeed();
    }

    // ── 13. Cultivation Bridge Drives RequirementComponent Auto-Suspension ─────

    public static void cultivationBridgeDrivesRequirementSuspension(GameTestHelper helper) {
        OriginSource source = spawnTestSubject(helper);
        Identifier gatedByRealm = id("test/req_realm_gated");
        Identifier ownerId = id("test/cultivation_bridge_owner");

        // Strip any pre-existing mob cultivation owners on ESSENCE_PATH
        if (AscensionOriginSourceHelper.hasPath(source, ESSENCE_PATH)) {
            for (Identifier existingOwner : List
                    .copyOf(AscensionOriginSourceHelper.getPathOwners(source, ESSENCE_PATH))) {
                AscensionOriginSourceHelper.removePath(source, ESSENCE_PATH, existingOwner);
            }
        }
        helper.assertFalse(AscensionOriginSourceHelper.hasPath(source, ESSENCE_PATH),
                "ESSENCE_PATH cleared before test");

        // 1. Add entity gated by major realm >= 1 while path is absent -> starts
        // suspended
        AscensionOriginSourceHelper.addEcsEntity(source, gatedByRealm);
        helper.assertTrue(getHolder(source).isSuspended(gatedByRealm),
                "Entity suspended while ESSENCE_PATH is missing");

        // 2. Grant ESSENCE_PATH at (0, 0) -> still below major 1 -> remains suspended
        AscensionOriginSourceHelper.addPath(source, ESSENCE_PATH, ownerId);
        PathInstance<?> path = AscensionOriginSourceHelper.getPathInstance(source, ESSENCE_PATH);
        helper.assertTrue(path != null, "Essence path must exist");
        path.handleRealmChange(Realm.of(0, 0), source);
        AscensionOriginSourceHelper.markPathDirty(source, ESSENCE_PATH);
        helper.assertTrue(getHolder(source).isSuspended(gatedByRealm),
                "Entity remains suspended at major realm 0");

        // 3. RealmUp to (1, 0) -> EcsCultivationEventBridge wakes up
        // RequirementComponent -> unsuspends on tick boundary
        path.handleRealmChange(Realm.of(1, 0), source);
        AscensionOriginSourceHelper.markPathDirty(source, ESSENCE_PATH);

        helper.runAfterDelay(1, () -> {
            helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, gatedByRealm),
                    "Cultivation bridge unsuspended entity at major realm 1");
            helper.assertFalse(getHolder(source).isSuspended(gatedByRealm),
                    "Entity removed from suspendedArchive");

            // 4. RealmDown to (0, 1) -> EcsCultivationEventBridge re-suspends entity on
            // tick boundary
            path.handleRealmChange(Realm.of(0, 1), source);
            AscensionOriginSourceHelper.markPathDirty(source, ESSENCE_PATH);
        });

        helper.runAfterDelay(2, () -> {
            helper.assertFalse(AscensionOriginSourceHelper.hasEcsEntity(source, gatedByRealm),
                    "Entity deactivated on RealmDown");
            helper.assertTrue(getHolder(source).isSuspended(gatedByRealm),
                    "Cultivation bridge re-suspended entity on RealmDown");

            // 5. Re-advance to (1, 0)
            path.handleRealmChange(Realm.of(1, 0), source);
            AscensionOriginSourceHelper.markPathDirty(source, ESSENCE_PATH);
        });

        helper.runAfterDelay(3, () -> {
            helper.assertTrue(AscensionOriginSourceHelper.hasEcsEntity(source, gatedByRealm),
                    "Entity unsuspended again at major realm 1");

            // Remove path -> re-suspends cleanly on tick boundary
            AscensionOriginSourceHelper.removePath(source, ESSENCE_PATH, ownerId);
        });

        helper.runAfterDelay(4, () -> {
            helper.assertTrue(getHolder(source).isSuspended(gatedByRealm),
                    "Cultivation bridge re-suspended entity when ESSENCE_PATH removed");

            assertInvariantsClean(helper, source);
            helper.succeed();
        });
    }
}
