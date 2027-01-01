package net.zic.ascension.gametest;

import net.minecraft.core.Holder;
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
import net.zic.ascension.api.ascension.core.path.PathInstance;
import net.zic.ascension.api.ascension.core.path.realm.Realm;
import net.zic.ascension.api.ascension.core.predicate.BoolPredicate;
import net.zic.ascension.api.ascension.core.predicate.CompiledBoolPredicate;
import net.zic.ascension.api.ascension.core.predicate.CompiledDoublePredicate;
import net.zic.ascension.api.ascension.core.predicate.NumberPredicate;
import net.zic.ascension.api.ascension.core.predicate.PredicateCompiler;
import net.zic.ascension.api.ascension.core.source.AscensionOriginSourceHelper;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.impl.core.component.on_added.StatGrowthComponent;
import net.zic.ascension.impl.core.predicate.AllOfPredicate;
import net.zic.ascension.impl.core.predicate.AnyOfPredicate;
import net.zic.ascension.impl.core.predicate.BoolOperand;
import net.zic.ascension.impl.core.predicate.BoolToNumberPredicate;
import net.zic.ascension.impl.core.predicate.ConditionalBoolPredicate;
import net.zic.ascension.impl.core.predicate.ConditionalNumberPredicate;
import net.zic.ascension.impl.core.predicate.CountTruePredicate;
import net.zic.ascension.impl.core.predicate.ForEachBoolPredicate;
import net.zic.ascension.impl.core.predicate.ForEachNumberPredicate;
import net.zic.ascension.impl.core.predicate.NotPredicate;
import net.zic.ascension.impl.core.predicate.NumberComparisonPredicate;
import net.zic.ascension.impl.core.predicate.NumberFunctionPredicate;
import net.zic.ascension.impl.core.predicate.NumberInRangePredicate;
import net.zic.ascension.impl.core.predicate.OneOfPredicate;
import net.zic.ascension.impl.core.predicate.Operand;
import net.zic.ascension.impl.core.predicate.SelfHasComponentPredicate;
import net.zic.ascension.impl.core.predicate.SelfIdPredicate;
import net.zic.ascension.impl.core.predicate.SisterEntityPredicate;
import net.zic.ascension.impl.core.predicate.legacy.PathMajorRealmPredicate;
import net.zic.ascension.impl.core.predicate.legacy.PathMinorRealmPredicate;
import net.zic.ascension.impl.core.predicate.legacy.PathStageNumberPredicate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.SplittableRandom;
import java.util.function.Consumer;

@EventBusSubscriber(modid = AscensionCraft.MOD_ID)
public final class PredicateParityFuzzerGameTests {

    private static final Identifier EMPTY_STRUCTURE = Identifier.withDefaultNamespace("empty");
    private static final Identifier ESSENCE_PATH = Identifier.fromNamespaceAndPath(
            AscensionCraft.MOD_ID, "foundation/essence");

    public static final DeferredRegister<Consumer<GameTestHelper>> TEST_FUNCTIONS = DeferredRegister
            .create(Registries.TEST_FUNCTION, AscensionCraft.MOD_ID);

    static {
        TEST_FUNCTIONS.register("fuzz_bool_predicate_compiler_parity",
                () -> PredicateParityFuzzerGameTests::fuzzBoolPredicateCompilerParity);
        TEST_FUNCTIONS.register("fuzz_number_predicate_compiler_parity",
                () -> PredicateParityFuzzerGameTests::fuzzNumberPredicateCompilerParity);
        TEST_FUNCTIONS.register("fuzz_constant_folding_and_edge_cases",
                () -> PredicateParityFuzzerGameTests::fuzzConstantFoldingAndEdgeCases);
    }

    @SubscribeEvent
    public static void onRegisterGameTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> env = event.registerEnvironment(testId("predicate_fuzzer_env"));

        registerFunctionTest(event, env, "fuzz_bool_predicate_compiler_parity");
        registerFunctionTest(event, env, "fuzz_number_predicate_compiler_parity");
        registerFunctionTest(event, env, "fuzz_constant_folding_and_edge_cases");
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

    private static Identifier entityId(String path) {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "ecs_entities/" + path);
    }

    private static OriginSource spawnTestSubject(GameTestHelper helper) {
        Zombie subject = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 2, 1);
        OriginSource source = AscensionOriginSourceHelper.getEntitySource(subject);
        helper.assertTrue(source != null, "Subject must have an OriginSource");
        return source;
    }

    private static boolean approxEquals(double a, double b) {
        if (!Double.isFinite(a) && !Double.isFinite(b)) {
            return true;
        }
        if (!Double.isFinite(a) || !Double.isFinite(b)) {
            return false;
        }
        double diff = Math.abs(a - b);
        return diff <= 1e-9 || diff <= 1e-7 * Math.max(Math.abs(a), Math.abs(b));
    }

    private static double sanitizeExpected(Number raw) {
        if (raw == null) {
            return 0.0D;
        }
        double d = raw.doubleValue();
        return Double.isFinite(d) ? d : 0.0D;
    }

    // ── State Setup Across Fuzz Phases ────────────────────────────────────────

    private static List<OriginSource> buildStateMatrix(GameTestHelper helper) {
        Identifier condA = entityId("test/cond_a");
        Identifier condB = entityId("test/cond_b");
        Identifier condZ = entityId("test/cond_z");
        Identifier ownerId = entityId("test/fuzz_owner");

        // State 0: Empty subject (no extra entities, no path)
        OriginSource s0 = spawnTestSubject(helper);

        // State 1: Only cond_a + path at (0, 0)
        OriginSource s1 = spawnTestSubject(helper);
        AscensionOriginSourceHelper.addEcsEntity(s1, condA);
        AscensionOriginSourceHelper.addPath(s1, ESSENCE_PATH, ownerId);
        PathInstance<?> p1 = AscensionOriginSourceHelper.getPathInstance(s1, ESSENCE_PATH);
        if (p1 != null) {
            p1.handleRealmChange(Realm.of(0, 0), s1);
        }

        // State 2: cond_a + cond_b + path at (2, 3)
        OriginSource s2 = spawnTestSubject(helper);
        AscensionOriginSourceHelper.addEcsEntity(s2, condA);
        AscensionOriginSourceHelper.addEcsEntity(s2, condB);
        AscensionOriginSourceHelper.addPath(s2, ESSENCE_PATH, ownerId);
        PathInstance<?> p2 = AscensionOriginSourceHelper.getPathInstance(s2, ESSENCE_PATH);
        if (p2 != null) {
            p2.handleRealmChange(Realm.of(2, 3), s2);
        }

        // State 3: cond_b + cond_z + path at (5, 1)
        OriginSource s3 = spawnTestSubject(helper);
        AscensionOriginSourceHelper.addEcsEntity(s3, condB);
        AscensionOriginSourceHelper.addEcsEntity(s3, condZ);
        AscensionOriginSourceHelper.addPath(s3, ESSENCE_PATH, ownerId);
        PathInstance<?> p3 = AscensionOriginSourceHelper.getPathInstance(s3, ESSENCE_PATH);
        if (p3 != null) {
            p3.handleRealmChange(Realm.of(5, 1), s3);
        }

        return List.of(s0, s1, s2, s3);
    }

    // ── Test 1: Fuzz 600 Nested BoolPredicate Trees Across 4 States ───────────

    public static void fuzzBoolPredicateCompilerParity(GameTestHelper helper) {
        PredicateCompiler.clearCache();
        List<OriginSource> states = buildStateMatrix(helper);
        SplittableRandom rng = new SplittableRandom(0x5EED_B00L);

        for (int i = 0; i < 600; i++) {
            int maxDepth = 1 + (i % 5);
            BoolPredicate pred = genBoolPredicate(rng, maxDepth);
            CompiledBoolPredicate compiled1 = PredicateCompiler.compileBool(pred);
            CompiledBoolPredicate compiled2 = PredicateCompiler.compileBool(pred);

            helper.assertTrue(compiled1 == compiled2,
                    "PredicateCompiler.compileBool must return cached instance on iteration " + i);

            for (int stateIdx = 0; stateIdx < states.size(); stateIdx++) {
                OriginSource src = states.get(stateIdx);
                boolean expected = Boolean.TRUE.equals(pred.check(src, null));
                boolean actual = compiled1.test(src, null);

                if (expected != actual) {
                    helper.fail("Bool parity mismatch at iter=" + i + " state=" + stateIdx
                            + " pred=" + pred.identifier() + ": expected=" + expected + " actual=" + actual);
                    return;
                }
            }
        }

        helper.succeed();
    }

    // ── Test 2: Fuzz 600 Nested NumberPredicate Trees Across 4 States ─────────

    public static void fuzzNumberPredicateCompilerParity(GameTestHelper helper) {
        PredicateCompiler.clearCache();
        List<OriginSource> states = buildStateMatrix(helper);
        SplittableRandom rng = new SplittableRandom(0x5EED_D00B_2026L);

        for (int i = 0; i < 600; i++) {
            int maxDepth = 1 + (i % 5);
            NumberPredicate pred = genNumberPredicate(rng, maxDepth);
            CompiledDoublePredicate compiled1 = PredicateCompiler.compileDouble(pred);
            CompiledDoublePredicate compiled2 = PredicateCompiler.compileDouble(pred);

            helper.assertTrue(compiled1 == compiled2,
                    "PredicateCompiler.compileDouble must return cached instance on iteration " + i);
            for (int stateIdx = 0; stateIdx < states.size(); stateIdx++) {
                OriginSource src = states.get(stateIdx);
                double expected = sanitizeExpected(pred.check(src, null));
                double actual = compiled1.eval(src, null);
                if (!approxEquals(expected, actual)) {
                    helper.fail("Number parity mismatch at iter=" + i + " state=" + stateIdx
                            + " pred=" + pred.identifier() + ": expected=" + expected + " actual=" + actual);
                    return;
                }
            }
        }
        helper.succeed();
    }

    // ── Test 3: Constant Folding, Div-by-Zero, Swapped Clamp, Type Guards ─────
    public static void fuzzConstantFoldingAndEdgeCases(GameTestHelper helper) {
        PredicateCompiler.clearCache();
        OriginSource src = spawnTestSubject(helper);
        SplittableRandom rng = new SplittableRandom(0xC045_7A47_2026L);
        // 1. Pure constant numeric trees must fold to CompiledDoublePredicate.Constant
        for (int i = 0; i < 200; i++) {
            NumberPredicate constTree = genConstantNumberPredicate(rng, 4);
            CompiledDoublePredicate compiled = PredicateCompiler.compileDouble(constTree);
            helper.assertTrue(compiled.isConstant(),
                    "Pure constant numeric tree must fold to Constant at iter=" + i);
            double expected = sanitizeExpected(constTree.check(src, null));
            double actual = compiled.eval(src, null);
            helper.assertTrue(approxEquals(expected, actual),
                    "Constant folded value mismatch at iter=" + i + ": expected=" + expected + " actual=" + actual);
        }
        // 2. Pure constant boolean trees must fold to ALWAYS_TRUE or ALWAYS_FALSE
        for (int i = 0; i < 200; i++) {
            BoolPredicate constBoolTree = genConstantBoolPredicate(rng, 4);
            CompiledBoolPredicate compiled = PredicateCompiler.compileBool(constBoolTree);
            helper.assertTrue(compiled.isConstant(),
                    "Pure constant boolean tree must fold to ALWAYS_TRUE/ALWAYS_FALSE at iter=" + i);
            boolean expected = Boolean.TRUE.equals(constBoolTree.check(src, null));
            boolean actual = compiled.test(src, null);
            helper.assertTrue(expected == actual,
                    "Constant folded bool mismatch at iter=" + i + ": expected=" + expected + " actual=" + actual);
        }
        // 3. Invalid non-bool predicate passed inside BoolOperand must match
        // interpreted behavior
        NumberPredicate numericPred = new PathMajorRealmPredicate(ESSENCE_PATH);
        BoolPredicate badNot = new NotPredicate(BoolOperand.ofPredicate(numericPred));
        BoolPredicate badCondBool = new ConditionalBoolPredicate(
                BoolOperand.ofPredicate(numericPred),
                BoolOperand.ofConstant(true),
                BoolOperand.ofConstant(true));
        BoolPredicate badAllOf = new AllOfPredicate(List.of(
                BoolOperand.ofConstant(true),
                BoolOperand.ofPredicate(numericPred)));
        BoolPredicate badAnyOf = new AnyOfPredicate(List.of(
                BoolOperand.ofPredicate(numericPred),
                BoolOperand.ofConstant(true)));
        for (BoolPredicate edgePred : List.of(badNot, badCondBool, badAllOf, badAnyOf)) {
            boolean expected = Boolean.TRUE.equals(edgePred.check(src, null));
            boolean actual = PredicateCompiler.compileBool(edgePred).test(src, null);
            helper.assertTrue(expected == actual,
                    "Type-guard parity mismatch for " + edgePred.identifier()
                            + ": expected=" + expected + " actual=" + actual);
        }
        helper.succeed();
    }

    // ── Random AST Generators ─────────────────────────────────────────────────
    private static BoolPredicate genBoolPredicate(SplittableRandom rng, int depth) {
        if (depth <= 0) {
            return genLeafBoolPredicate(rng);
        }
        return switch (rng.nextInt(9)) {
            case 0 -> genLeafBoolPredicate(rng);
            case 1 -> {
                int count = rng.nextInt(0, 6);
                List<BoolOperand> ops = new ArrayList<>(count);
                for (int i = 0; i < count; i++) {
                    ops.add(genBoolOperand(rng, depth - 1));
                }
                yield new AllOfPredicate(ops);
            }
            case 2 -> {
                int count = rng.nextInt(0, 6);
                List<BoolOperand> ops = new ArrayList<>(count);
                for (int i = 0; i < count; i++) {
                    ops.add(genBoolOperand(rng, depth - 1));
                }
                yield new AnyOfPredicate(ops);
            }
            case 3 -> {
                int count = rng.nextInt(0, 6);
                List<BoolOperand> ops = new ArrayList<>(count);
                for (int i = 0; i < count; i++) {
                    ops.add(genBoolOperand(rng, depth - 1));
                }
                yield new OneOfPredicate(ops);
            }
            case 4 -> new NotPredicate(genBoolOperand(rng, depth - 1));
            case 5 -> new ConditionalBoolPredicate(
                    genBoolOperand(rng, depth - 1),
                    genBoolOperand(rng, depth - 1),
                    genBoolOperand(rng, depth - 1));
            case 6 -> new NumberInRangePredicate(
                    genOperand(rng, depth - 1),
                    rng.nextInt(4) == 0 ? Optional.empty() : Optional.of(genOperand(rng, depth - 1)),
                    rng.nextInt(4) == 0 ? Optional.empty() : Optional.of(genOperand(rng, depth - 1)));
            case 7 -> {
                ForEachBoolPredicate.Mode[] modes = ForEachBoolPredicate.Mode.values();
                yield new ForEachBoolPredicate(
                        modes[rng.nextInt(modes.length)],
                        rng.nextBoolean() ? Optional.of(genSelfFilterOperand(rng)) : Optional.empty(),
                        genBoolOperand(rng, depth - 1));
            }
            default -> {
                NumberComparisonPredicate.Operator[] ops = NumberComparisonPredicate.Operator.values();
                yield new NumberComparisonPredicate(
                        genOperand(rng, depth - 1),
                        ops[rng.nextInt(ops.length)],
                        genOperand(rng, depth - 1));
            }
        };
    }

    private static BoolPredicate genLeafBoolPredicate(SplittableRandom rng) {
        return switch (rng.nextInt(6)) {
            case 0 -> new SisterEntityPredicate(entityId("test/cond_a"), Optional.empty());
            case 1 -> new SisterEntityPredicate(entityId("test/cond_b"), Optional.empty());
            case 2 -> new SisterEntityPredicate(entityId("test/cond_z"), Optional.empty());
            case 3 -> genSelfFilterPredicate(rng);
            case 4 -> new NumberInRangePredicate(
                    genLeafOperand(rng),
                    Optional.of(Operand.ofConstant(randomInterestingDouble(rng))),
                    Optional.of(Operand.ofConstant(randomInterestingDouble(rng))));
            default -> {
                NumberComparisonPredicate.Operator[] ops = NumberComparisonPredicate.Operator.values();
                yield new NumberComparisonPredicate(
                        genLeafOperand(rng),
                        ops[rng.nextInt(ops.length)],
                        genLeafOperand(rng));
            }
        };
    }

    private static BoolOperand genSelfFilterOperand(SplittableRandom rng) {
        return BoolOperand.ofPredicate(genSelfFilterPredicate(rng));
    }

    private static BoolPredicate genSelfFilterPredicate(SplittableRandom rng) {
        return switch (rng.nextInt(4)) {
            case 0 -> new SelfIdPredicate(Optional.of(entityId("test/cond_a")), Optional.empty());
            case 1 -> new SelfIdPredicate(Optional.empty(), Optional.of("ascension:ecs_entities/test/"));
            case 2 -> new SelfHasComponentPredicate(StatGrowthComponent.getIdentifier());
            default -> new SelfIdPredicate(Optional.empty(), Optional.empty());
        };
    }

    private static BoolOperand genBoolOperand(SplittableRandom rng, int depth) {
        if (rng.nextInt(4) == 0) {
            return BoolOperand.ofConstant(rng.nextBoolean());
        }
        return BoolOperand.ofPredicate(genBoolPredicate(rng, depth));
    }

    private static NumberPredicate genNumberPredicate(SplittableRandom rng, int depth) {
        if (depth <= 0) {
            return genLeafNumberPredicate(rng);
        }
        int choice = rng.nextInt(8);
        if (choice == 0) {
            return new ConditionalNumberPredicate(
                    genBoolOperand(rng, depth - 1),
                    genOperand(rng, depth - 1),
                    genOperand(rng, depth - 1));
        }
        if (choice == 1) {
            return new BoolToNumberPredicate(genBoolOperand(rng, depth - 1));
        }
        if (choice == 2) {
            int count = rng.nextInt(0, 6);
            List<BoolOperand> ops = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                ops.add(genBoolOperand(rng, depth - 1));
            }
            return new CountTruePredicate(ops);
        }
        if (choice == 3) {
            ForEachNumberPredicate.Mode[] modes = ForEachNumberPredicate.Mode.values();
            return new ForEachNumberPredicate(
                    modes[rng.nextInt(modes.length)],
                    rng.nextBoolean() ? Optional.of(genSelfFilterOperand(rng)) : Optional.empty(),
                    genOperand(rng, depth - 1));
        }
        NumberFunctionPredicate.Operation[] allOps = NumberFunctionPredicate.Operation.values();
        NumberFunctionPredicate.Operation op = allOps[rng.nextInt(allOps.length)];
        return switch (op) {
            case ADD, MULTIPLY, MIN, MAX -> {
                if (rng.nextBoolean()) {
                    int count = rng.nextInt(1, 5);
                    List<Operand> list = new ArrayList<>(count);
                    for (int i = 0; i < count; i++) {
                        list.add(genOperand(rng, depth - 1));
                    }
                    yield new NumberFunctionPredicate(
                            op, Optional.empty(), Optional.of(list), Optional.empty(),
                            Optional.empty(), Optional.empty());
                } else {
                    yield new NumberFunctionPredicate(
                            op, Optional.of(genOperand(rng, depth - 1)), Optional.empty(),
                            Optional.of(genOperand(rng, depth - 1)), Optional.empty(), Optional.empty());
                }
            }
            case SUBTRACT, DIVIDE, MOD, POW, LOG -> new NumberFunctionPredicate(
                    op,
                    Optional.of(genOperand(rng, depth - 1)),
                    Optional.empty(),
                    Optional.of(genDivisorOrPowerOperand(rng, op, depth - 1)),
                    Optional.empty(),
                    Optional.empty());
            case CLAMP, LERP, SMOOTHSTEP -> {
                double a = randomInterestingDouble(rng);
                double b = randomInterestingDouble(rng);
                yield new NumberFunctionPredicate(
                        op,
                        Optional.of(genOperand(rng, depth - 1)),
                        Optional.empty(),
                        Optional.empty(),
                        rng.nextInt(5) == 0 ? Optional.empty() : Optional.of(a),
                        rng.nextInt(5) == 0 ? Optional.empty() : Optional.of(b));
            }
            case STEP -> new NumberFunctionPredicate(
                    op,
                    Optional.of(genOperand(rng, depth - 1)),
                    Optional.empty(),
                    Optional.empty(),
                    rng.nextBoolean() ? Optional.of(randomInterestingDouble(rng)) : Optional.empty(),
                    Optional.empty());
            case NEGATE, INVERSE, ABS, SIGN, FLOOR, CEIL, ROUND, SQRT, LN, EXP -> new NumberFunctionPredicate(
                    op,
                    Optional.of(genOperand(rng, depth - 1)),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty());
        };
    }

    private static NumberPredicate genLeafNumberPredicate(SplittableRandom rng) {
        return switch (rng.nextInt(4)) {
            case 0 -> new PathStageNumberPredicate(ESSENCE_PATH);
            case 1 -> new PathMajorRealmPredicate(ESSENCE_PATH);
            case 2 -> new PathMinorRealmPredicate(ESSENCE_PATH);
            default -> new NumberFunctionPredicate(
                    NumberFunctionPredicate.Operation.ADD,
                    Optional.of(Operand.ofConstant(randomInterestingDouble(rng))),
                    Optional.empty(),
                    Optional.of(Operand.ofConstant(randomInterestingDouble(rng))),
                    Optional.empty(),
                    Optional.empty());
        };
    }

    private static Operand genOperand(SplittableRandom rng, int depth) {
        if (depth <= 0 || rng.nextInt(3) == 0) {
            return genLeafOperand(rng);
        }
        return Operand.ofPredicate(genNumberPredicate(rng, depth));
    }

    private static Operand genLeafOperand(SplittableRandom rng) {
        if (rng.nextBoolean()) {
            return Operand.ofConstant(randomInterestingDouble(rng));
        }
        return Operand.ofPredicate(genLeafNumberPredicate(rng));
    }

    private static Operand genDivisorOrPowerOperand(
            SplittableRandom rng,
            NumberFunctionPredicate.Operation op,
            int depth) {
        if (op == NumberFunctionPredicate.Operation.POW) {
            // Keep exponents modest so Math.pow produces finite values regularly
            return Operand.ofConstant(rng.nextInt(-3, 5));
        }
        if (op == NumberFunctionPredicate.Operation.LOG) {
            return switch (rng.nextInt(4)) {
                case 0 -> Operand.ofConstant(2.0D);
                case 1 -> Operand.ofConstant(10.0D);
                case 2 -> Operand.ofConstant(1.0D); // stresses invalid base==1 guard
                default -> Operand.ofConstant(-2.0D); // stresses invalid base<=0 guard
            };
        }

        // Include 0.0 and tiny epsilons 20% of the time to stress divide-by-zero guards
        if (rng.nextInt(5) == 0) {
            return Operand.ofConstant(rng.nextBoolean() ? 0.0D : 1e-13);
        }
        return genOperand(rng, depth);
    }

    private static double randomInterestingDouble(SplittableRandom rng) {
        return switch (rng.nextInt(8)) {
            case 0 -> 0.0D;
            case 1 -> -0.0D;
            case 2 -> 1.0D;
            case 3 -> -1.0D;
            case 4 -> 0.5D;
            case 5 -> -2.5D;
            case 6 -> 10.0D;
            default -> Math.round((rng.nextDouble(-20.0D, 20.0D)) * 100.0D) / 100.0D;
        };
    }

    // ── Pure Constant Generators for Constant-Folding Tests ───────────────────
    private static NumberPredicate genConstantNumberPredicate(SplittableRandom rng, int depth) {
        if (depth <= 0) {
            return new NumberFunctionPredicate(
                    NumberFunctionPredicate.Operation.NEGATE,
                    Optional.of(Operand.ofConstant(randomInterestingDouble(rng))),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty());
        }
        if (rng.nextInt(5) == 0) {
            return new BoolToNumberPredicate(BoolOperand.ofPredicate(genConstantBoolPredicate(rng, depth - 1)));
        }
        if (rng.nextInt(5) == 0) {
            return new CountTruePredicate(List.of(
                    BoolOperand.ofConstant(rng.nextBoolean()),
                    BoolOperand.ofPredicate(genConstantBoolPredicate(rng, depth - 1))));
        }
        NumberFunctionPredicate.Operation[] ops = {
                NumberFunctionPredicate.Operation.ADD,
                NumberFunctionPredicate.Operation.SUBTRACT,
                NumberFunctionPredicate.Operation.MULTIPLY,
                NumberFunctionPredicate.Operation.DIVIDE,
                NumberFunctionPredicate.Operation.MOD,
                NumberFunctionPredicate.Operation.LOG,
                NumberFunctionPredicate.Operation.ABS,
                NumberFunctionPredicate.Operation.SIGN,
                NumberFunctionPredicate.Operation.FLOOR,
                NumberFunctionPredicate.Operation.CEIL,
                NumberFunctionPredicate.Operation.LERP,
                NumberFunctionPredicate.Operation.SMOOTHSTEP,
                NumberFunctionPredicate.Operation.LN,
                NumberFunctionPredicate.Operation.EXP,
                NumberFunctionPredicate.Operation.CLAMP,
                NumberFunctionPredicate.Operation.MIN,
                NumberFunctionPredicate.Operation.MAX
        };
        NumberFunctionPredicate.Operation op = ops[rng.nextInt(ops.length)];
        Operand left = rng.nextBoolean()
                ? Operand.ofConstant(randomInterestingDouble(rng))
                : Operand.ofPredicate(genConstantNumberPredicate(rng, depth - 1));
        Operand right = rng.nextBoolean()
                ? Operand.ofConstant(randomInterestingDouble(rng))
                : Operand.ofPredicate(genConstantNumberPredicate(rng, depth - 1));
        return new NumberFunctionPredicate(
                op,
                Optional.of(left),
                Optional.empty(),
                Optional.of(right),
                Optional.of(-5.0D),
                Optional.of(5.0D));
    }

    private static BoolPredicate genConstantBoolPredicate(SplittableRandom rng, int depth) {
        if (depth <= 0) {
            NumberComparisonPredicate.Operator[] ops = NumberComparisonPredicate.Operator.values();
            return new NumberComparisonPredicate(
                    Operand.ofConstant(randomInterestingDouble(rng)),
                    ops[rng.nextInt(ops.length)],
                    Operand.ofConstant(randomInterestingDouble(rng)));
        }

        return switch (rng.nextInt(6)) {
            case 0 -> new NotPredicate(BoolOperand.ofPredicate(genConstantBoolPredicate(rng, depth - 1)));
            case 1 -> new AllOfPredicate(List.of(
                    BoolOperand.ofConstant(rng.nextBoolean()),
                    BoolOperand.ofPredicate(genConstantBoolPredicate(rng, depth - 1))));
            case 2 -> new AnyOfPredicate(List.of(
                    BoolOperand.ofConstant(rng.nextBoolean()),
                    BoolOperand.ofPredicate(genConstantBoolPredicate(rng, depth - 1))));
            case 3 -> new OneOfPredicate(List.of(
                    BoolOperand.ofConstant(rng.nextBoolean()),
                    BoolOperand.ofPredicate(genConstantBoolPredicate(rng, depth - 1))));
            case 4 -> new NumberInRangePredicate(
                    Operand.ofPredicate(genConstantNumberPredicate(rng, depth - 1)),
                    Optional.of(Operand.ofConstant(-10.0D)),
                    Optional.of(Operand.ofConstant(10.0D)));
            default -> new ConditionalBoolPredicate(
                    BoolOperand.ofPredicate(genConstantBoolPredicate(rng, depth - 1)),
                    BoolOperand.ofConstant(rng.nextBoolean()),
                    BoolOperand.ofConstant(rng.nextBoolean()));
        };
    }
}
