package net.zic.ascension.api.ascension.core.predicate;

import com.mojang.datafixers.util.Either;
import net.minecraft.resources.Identifier;
import net.zic.ascension.api.ascension.core.CoreDataSources;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityHolder;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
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

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class PredicateCompiler {
    private static final double EPSILON = 1e-12;

    private static final Map<EcsPredicate, CompiledBoolPredicate> BOOL_CACHE = Collections
            .synchronizedMap(new IdentityHashMap<>());
    private static final Map<EcsPredicate, CompiledDoublePredicate> DOUBLE_CACHE = Collections
            .synchronizedMap(new IdentityHashMap<>());

    private PredicateCompiler() {
    }

    public static void clearCache() {
        BOOL_CACHE.clear();
        DOUBLE_CACHE.clear();
    }

    // ── Boolean Compilation ───────────────────────────────────────────────────

    public static CompiledBoolPredicate compileBoolOperand(BoolOperand operand) {
        if (operand == null) {
            return CompiledBoolPredicate.ALWAYS_FALSE;
        }
        Either<Boolean, EcsPredicate> either = operand.value();
        if (either.left().isPresent()) {
            return either.left().get()
                    ? CompiledBoolPredicate.ALWAYS_TRUE
                    : CompiledBoolPredicate.ALWAYS_FALSE;
        }
        return compileBool(either.right().orElse(null));
    }

    public static CompiledBoolPredicate compileBool(EcsPredicate predicate) {
        if (predicate == null) {
            return CompiledBoolPredicate.ALWAYS_FALSE;
        }
        CompiledBoolPredicate cached = BOOL_CACHE.get(predicate);
        if (cached != null) {
            return cached;
        }
        CompiledBoolPredicate compiled = compileBoolUncached(predicate);
        BOOL_CACHE.put(predicate, compiled);
        return compiled;
    }

    private static CompiledBoolPredicate compileBoolUncached(EcsPredicate predicate) {
        if (!(predicate instanceof BoolPredicate boolPred)) {
            return CompiledBoolPredicate.ALWAYS_FALSE;
        }
        if (predicate instanceof AllOfPredicate allOf) {
            return compileAllOf(allOf.getOperands());
        }
        if (predicate instanceof AnyOfPredicate anyOf) {
            return compileAnyOf(anyOf.getOperands());
        }
        if (predicate instanceof OneOfPredicate oneOf) {
            return compileOneOf(oneOf.getOperands());
        }
        if (predicate instanceof NotPredicate not) {
            if (not.getOperand().value().right().isPresent()
                    && !(not.getOperand().value().right().get() instanceof BoolPredicate)) {
                return CompiledBoolPredicate.ALWAYS_FALSE;
            }
            CompiledBoolPredicate compiledInner = compileBoolOperand(not.getOperand());
            if (compiledInner == CompiledBoolPredicate.ALWAYS_TRUE) {
                return CompiledBoolPredicate.ALWAYS_FALSE;
            }
            if (compiledInner == CompiledBoolPredicate.ALWAYS_FALSE) {
                return CompiledBoolPredicate.ALWAYS_TRUE;
            }
            return (src, inst) -> !compiledInner.test(src, inst);
        }

        if (predicate instanceof ConditionalBoolPredicate condBool) {
            if (condBool.getCondition().value().right().isPresent()
                    && !(condBool.getCondition().value().right().get() instanceof BoolPredicate)) {
                return CompiledBoolPredicate.ALWAYS_FALSE;
            }
            CompiledBoolPredicate cond = compileBoolOperand(condBool.getCondition());
            CompiledBoolPredicate thenBranch = compileBoolOperand(condBool.getThenOperand());
            CompiledBoolPredicate elseBranch = compileBoolOperand(condBool.getElseOperand());

            if (cond == CompiledBoolPredicate.ALWAYS_TRUE) {
                return thenBranch;
            }
            if (cond == CompiledBoolPredicate.ALWAYS_FALSE) {
                return elseBranch;
            }
            return (src, inst) -> cond.test(src, inst)
                    ? thenBranch.test(src, inst)
                    : elseBranch.test(src, inst);
        }
        if (predicate instanceof NumberComparisonPredicate cmp) {
            return compileComparison(cmp);
        }

        if (predicate instanceof NumberInRangePredicate inRange) {
            return compileNumberInRange(inRange);
        }
        if (predicate instanceof SelfHasComponentPredicate selfHasComp) {
            Identifier compId = selfHasComp.getComponentId();
            return (src, inst) -> inst != null && inst.getComponentHolder().getComponent(compId) != null;
        }
        if (predicate instanceof SelfIdPredicate selfId) {
            Optional<Identifier> targetId = selfId.getId();
            Optional<String> targetPrefix = selfId.getPrefix();
            if (targetId.isEmpty() && targetPrefix.isEmpty()) {
                return CompiledBoolPredicate.ALWAYS_FALSE;
            }
            return (src, inst) -> {
                if (inst == null) {
                    return false;
                }
                Identifier entityId = inst.getEcsEntityId();
                if (targetId.isPresent() && !entityId.equals(targetId.get())) {
                    return false;
                }
                return targetPrefix.isEmpty() || entityId.toString().startsWith(targetPrefix.get());
            };
        }
        if (predicate instanceof ForEachBoolPredicate forEachBool) {
            return compileForEachBool(forEachBool);
        }
        if (predicate instanceof SisterEntityPredicate sister) {
            return compileSisterEntity(sister);
        }

        return (src, inst) -> Boolean.TRUE.equals(boolPred.check(src, inst));
    }

    private static CompiledBoolPredicate compileAllOf(List<BoolOperand> operands) {
        List<CompiledBoolPredicate> active = new ArrayList<>(operands.size());
        for (BoolOperand op : operands) {
            CompiledBoolPredicate compiled = compileBoolOperand(op);
            if (compiled == CompiledBoolPredicate.ALWAYS_FALSE) {
                return CompiledBoolPredicate.ALWAYS_FALSE;
            }
            if (compiled != CompiledBoolPredicate.ALWAYS_TRUE) {
                active.add(compiled);
            }
        }
        return switch (active.size()) {
            case 0 -> CompiledBoolPredicate.ALWAYS_TRUE;
            case 1 -> active.getFirst();
            case 2 -> {
                var p0 = active.get(0);
                var p1 = active.get(1);
                yield (src, inst) -> p0.test(src, inst) && p1.test(src, inst);
            }
            case 3 -> {
                var p0 = active.get(0);
                var p1 = active.get(1);
                var p2 = active.get(2);
                yield (src, inst) -> p0.test(src, inst) && p1.test(src, inst) && p2.test(src, inst);
            }
            default -> {
                CompiledBoolPredicate[] arr = active.toArray(CompiledBoolPredicate[]::new);
                yield (src, inst) -> {
                    for (CompiledBoolPredicate p : arr) {
                        if (!p.test(src, inst)) {
                            return false;
                        }
                    }
                    return true;
                };
            }
        };
    }

    private static CompiledBoolPredicate compileAnyOf(List<BoolOperand> operands) {
        List<CompiledBoolPredicate> active = new ArrayList<>(operands.size());
        for (BoolOperand op : operands) {
            CompiledBoolPredicate compiled = compileBoolOperand(op);
            if (compiled == CompiledBoolPredicate.ALWAYS_TRUE) {
                return CompiledBoolPredicate.ALWAYS_TRUE;
            }
            if (compiled != CompiledBoolPredicate.ALWAYS_FALSE) {
                active.add(compiled);
            }
        }
        return switch (active.size()) {
            case 0 -> CompiledBoolPredicate.ALWAYS_FALSE;
            case 1 -> active.getFirst();
            case 2 -> {
                var p0 = active.get(0);
                var p1 = active.get(1);
                yield (src, inst) -> p0.test(src, inst) || p1.test(src, inst);
            }
            case 3 -> {
                var p0 = active.get(0);
                var p1 = active.get(1);
                var p2 = active.get(2);
                yield (src, inst) -> p0.test(src, inst) || p1.test(src, inst) || p2.test(src, inst);
            }
            default -> {
                CompiledBoolPredicate[] arr = active.toArray(CompiledBoolPredicate[]::new);
                yield (src, inst) -> {
                    for (CompiledBoolPredicate p : arr) {
                        if (p.test(src, inst)) {
                            return true;
                        }
                    }
                    return false;
                };
            }
        };
    }

    private static CompiledBoolPredicate compileSisterEntity(SisterEntityPredicate sister) {
        Identifier targetId = sister.getSister();
        Optional<Identifier> requiredComp = sister.getComponentId();
        if (requiredComp.isEmpty()) {
            return (src, inst) -> {
                if (src == null || !src.hasDataSource(CoreDataSources.ECS_ENTITY_DATA_SOURCE.get())) {
                    return false;
                }
                EcsEntityHolder holder = src.getDataSource(CoreDataSources.ECS_ENTITY_DATA_SOURCE.get());
                return holder != null && holder.hasEcsEntity(targetId);
            };
        }
        Identifier compId = requiredComp.get();
        return (src, inst) -> {
            if (src == null || !src.hasDataSource(CoreDataSources.ECS_ENTITY_DATA_SOURCE.get())) {
                return false;
            }
            EcsEntityHolder holder = src.getDataSource(CoreDataSources.ECS_ENTITY_DATA_SOURCE.get());
            if (holder == null) {
                return false;
            }
            EcsEntityInstance target = holder.getEcsEntity(targetId);
            return target != null && target.getComponentHolder().hasComponent(compId);
        };
    }

    private static CompiledBoolPredicate compileComparison(NumberComparisonPredicate cmp) {
        CompiledDoublePredicate left = compileOperand(cmp.getPredicate());
        CompiledDoublePredicate right = compileOperand(cmp.getTarget());
        NumberComparisonPredicate.Operator op = cmp.getOperator();

        if (left.isConstant() && right.isConstant()) {
            boolean result = evalComparison(op, left.constantValue(), right.constantValue());
            return result ? CompiledBoolPredicate.ALWAYS_TRUE : CompiledBoolPredicate.ALWAYS_FALSE;
        }

        return switch (op) {
            case EQUAL -> (src, inst) -> {
                double a = left.eval(src, inst);
                double b = right.eval(src, inst);
                return Double.isFinite(a) && Double.isFinite(b) && approxEqual(a, b);
            };
            case NOT_EQUAL -> (src, inst) -> {
                double a = left.eval(src, inst);
                double b = right.eval(src, inst);
                return Double.isFinite(a) && Double.isFinite(b) && !approxEqual(a, b);
            };
            case GREATER_THAN -> (src, inst) -> {
                double a = left.eval(src, inst);
                double b = right.eval(src, inst);
                return Double.isFinite(a) && Double.isFinite(b) && (a > b && !approxEqual(a, b));
            };
            case GREATER_THAN_OR_EQUAL -> (src, inst) -> {
                double a = left.eval(src, inst);
                double b = right.eval(src, inst);
                return Double.isFinite(a) && Double.isFinite(b) && (a > b || approxEqual(a, b));
            };
            case LESS_THAN -> (src, inst) -> {
                double a = left.eval(src, inst);
                double b = right.eval(src, inst);
                return Double.isFinite(a) && Double.isFinite(b) && (a < b && !approxEqual(a, b));
            };
            case LESS_THAN_OR_EQUAL -> (src, inst) -> {
                double a = left.eval(src, inst);
                double b = right.eval(src, inst);
                return Double.isFinite(a) && Double.isFinite(b) && (a < b || approxEqual(a, b));
            };
        };
    }

    private static boolean evalComparison(NumberComparisonPredicate.Operator op, double a, double b) {
        if (!Double.isFinite(a) || !Double.isFinite(b)) {
            return false;
        }
        if (a == 0.0D) {
            a = 0.0D;
        }
        if (b == 0.0D) {
            b = 0.0D;
        }
        return switch (op) {
            case EQUAL -> approxEqual(a, b);
            case NOT_EQUAL -> !approxEqual(a, b);
            case GREATER_THAN -> a > b && !approxEqual(a, b);
            case GREATER_THAN_OR_EQUAL -> a > b || approxEqual(a, b);
            case LESS_THAN -> a < b && !approxEqual(a, b);
            case LESS_THAN_OR_EQUAL -> a < b || approxEqual(a, b);
        };
    }

    private static boolean approxEqual(double a, double b) {
        double diff = Math.abs(a - b);
        return diff <= 1e-12 || diff <= 1e-10 * Math.max(Math.abs(a), Math.abs(b));
    }

    // ── Double (Numeric) Compilation ──────────────────────────────────────────
    public static CompiledDoublePredicate compileDouble(EcsPredicate predicate) {
        if (predicate == null) {
            return CompiledDoublePredicate.constant(0.0D);
        }
        CompiledDoublePredicate cached = DOUBLE_CACHE.get(predicate);
        if (cached != null) {
            return cached;
        }
        CompiledDoublePredicate compiled = compileDoubleUncached(predicate);
        DOUBLE_CACHE.put(predicate, compiled);
        return compiled;
    }

    public static CompiledDoublePredicate compileOperand(Operand operand) {
        if (operand == null) {
            return CompiledDoublePredicate.constant(0.0D);
        }
        Either<Double, EcsPredicate> either = operand.value();
        if (either.left().isPresent()) {
            return CompiledDoublePredicate.constant(either.left().get());
        }
        return compileDouble(either.right().orElse(null));
    }

    private static CompiledDoublePredicate compileDoubleUncached(EcsPredicate predicate) {
        if (!(predicate instanceof NumberPredicate numPred)) {
            return CompiledDoublePredicate.constant(0.0D);
        }
        if (predicate instanceof ConditionalNumberPredicate condNum) {
            CompiledBoolPredicate cond = compileBoolOperand(condNum.getCondition());
            CompiledDoublePredicate thenBranch = compileOperand(condNum.getThenOperand());
            CompiledDoublePredicate elseBranch = compileOperand(condNum.getElseOperand());
            if (cond == CompiledBoolPredicate.ALWAYS_TRUE) {
                return thenBranch;
            }
            if (cond == CompiledBoolPredicate.ALWAYS_FALSE) {
                return elseBranch;
            }
            return (src, inst) -> cond.test(src, inst)
                    ? thenBranch.eval(src, inst)
                    : elseBranch.eval(src, inst);
        }

        if (predicate instanceof BoolToNumberPredicate boolToNum) {
            CompiledBoolPredicate inner = compileBoolOperand(boolToNum.getPredicate());
            if (inner == CompiledBoolPredicate.ALWAYS_TRUE) {
                return CompiledDoublePredicate.constant(1.0D);
            }
            if (inner == CompiledBoolPredicate.ALWAYS_FALSE) {
                return CompiledDoublePredicate.constant(0.0D);
            }
            return (src, inst) -> inner.test(src, inst) ? 1.0D : 0.0D;
        }
        if (predicate instanceof CountTruePredicate countTrue) {
            return compileCountTrue(countTrue.getOperands());
        }
        if (predicate instanceof ForEachNumberPredicate forEachNum) {
            return compileForEachNumber(forEachNum);
        }
        if (predicate instanceof NumberFunctionPredicate fn) {
            return compileNumberFunction(fn);
        }
        return (src, inst) -> {
            Number res = numPred.check(src, inst);
            double d = res == null ? 0.0D : res.doubleValue();
            return Double.isFinite(d) ? d : 0.0D;
        };
    }

    private static CompiledDoublePredicate compileNumberFunction(NumberFunctionPredicate fn) {
        NumberFunctionPredicate.Operation op = fn.getOp();
        if (op == NumberFunctionPredicate.Operation.ADD
                || op == NumberFunctionPredicate.Operation.MULTIPLY
                || op == NumberFunctionPredicate.Operation.MIN
                || op == NumberFunctionPredicate.Operation.MAX) {
            List<CompiledDoublePredicate> items = new ArrayList<>();
            fn.getPredicate().ifPresent(p -> items.add(compileOperand(p)));
            fn.getPredicates().ifPresent(list -> {
                for (Operand o : list) {
                    items.add(compileOperand(o));
                }
            });
            fn.getRight().ifPresent(r -> items.add(compileOperand(r)));
            if (items.isEmpty()) {
                return CompiledDoublePredicate.constant(0.0D);
            }
            boolean allConst = true;
            for (CompiledDoublePredicate c : items) {
                if (!c.isConstant()) {
                    allConst = false;
                    break;
                }
            }
            if (allConst) {
                double acc = switch (op) {
                    case ADD -> 0.0D;
                    case MULTIPLY -> 1.0D;
                    case MIN -> Double.POSITIVE_INFINITY;
                    case MAX -> Double.NEGATIVE_INFINITY;
                    default -> 0.0D;
                };
                for (CompiledDoublePredicate c : items) {
                    double v = c.constantValue();
                    acc = switch (op) {
                        case ADD -> acc + v;
                        case MULTIPLY -> acc * v;
                        case MIN -> Math.min(acc, v);
                        case MAX -> Math.max(acc, v);
                        default -> acc;
                    };
                }
                return CompiledDoublePredicate.constant(acc);
            }
            if (items.size() == 1) {
                return items.getFirst();
            }
            if (items.size() == 2) {
                var a = items.get(0);
                var b = items.get(1);
                return switch (op) {
                    case ADD -> (src, inst) -> sanitize(a.eval(src, inst) + b.eval(src, inst));
                    case MULTIPLY -> (src, inst) -> sanitize(a.eval(src, inst) * b.eval(src, inst));
                    case MIN -> (src, inst) -> sanitize(Math.min(a.eval(src, inst), b.eval(src, inst)));
                    case MAX -> (src, inst) -> sanitize(Math.max(a.eval(src, inst), b.eval(src, inst)));
                    default -> CompiledDoublePredicate.constant(0.0D);
                };
            }
            CompiledDoublePredicate[] arr = items.toArray(CompiledDoublePredicate[]::new);
            return switch (op) {
                case ADD -> (src, inst) -> {
                    double sum = 0.0D;
                    for (CompiledDoublePredicate p : arr) {
                        sum += p.eval(src, inst);
                    }
                    return sanitize(sum);
                };
                case MULTIPLY -> (src, inst) -> {
                    double prod = 1.0D;
                    for (CompiledDoublePredicate p : arr) {
                        prod *= p.eval(src, inst);
                    }
                    return sanitize(prod);
                };
                case MIN -> (src, inst) -> {
                    double best = Double.POSITIVE_INFINITY;
                    for (CompiledDoublePredicate p : arr) {
                        best = Math.min(best, p.eval(src, inst));
                    }
                    return sanitize(best);
                };
                case MAX -> (src, inst) -> {
                    double best = Double.NEGATIVE_INFINITY;
                    for (CompiledDoublePredicate p : arr) {
                        best = Math.max(best, p.eval(src, inst));
                    }
                    return sanitize(best);
                };
                default -> CompiledDoublePredicate.constant(0.0D);
            };
        }
        if (op == NumberFunctionPredicate.Operation.SUBTRACT
                || op == NumberFunctionPredicate.Operation.DIVIDE
                || op == NumberFunctionPredicate.Operation.MOD
                || op == NumberFunctionPredicate.Operation.POW
                || op == NumberFunctionPredicate.Operation.LOG) {
            if (fn.getPredicate().isEmpty() || fn.getRight().isEmpty()) {
                return CompiledDoublePredicate.constant(0.0D);
            }
            CompiledDoublePredicate left = compileOperand(fn.getPredicate().get());
            CompiledDoublePredicate right = compileOperand(fn.getRight().get());
            CompiledDoublePredicate compiled = switch (op) {
                case SUBTRACT -> (src, inst) -> sanitize(left.eval(src, inst) - right.eval(src, inst));
                case DIVIDE -> (src, inst) -> {
                    double denom = right.eval(src, inst);
                    return Math.abs(denom) <= EPSILON ? 0.0D : sanitize(left.eval(src, inst) / denom);
                };
                case MOD -> (src, inst) -> {
                    double denom = right.eval(src, inst);
                    return Math.abs(denom) <= EPSILON ? 0.0D : sanitize(left.eval(src, inst) % denom);
                };
                case POW -> (src, inst) -> sanitize(Math.pow(left.eval(src, inst), right.eval(src, inst)));
                case LOG -> (src, inst) -> {
                    double value = left.eval(src, inst);
                    double base = right.eval(src, inst);
                    if (value <= 0.0D || base <= 0.0D || approxEqual(base, 1.0D)) {
                        return 0.0D;
                    }
                    return sanitize(Math.log(value) / Math.log(base));
                };
                default -> CompiledDoublePredicate.constant(0.0D);
            };
            if (left.isConstant() && right.isConstant()) {
                return CompiledDoublePredicate.constant(compiled.eval(null, null));
            }
            return compiled;
        }
        if (fn.getPredicate().isEmpty()) {
            return CompiledDoublePredicate.constant(0.0D);
        }
        CompiledDoublePredicate primary = compileOperand(fn.getPredicate().get());
        double rawMin = fn.getMin().orElse(Double.NEGATIVE_INFINITY);
        double rawMax = fn.getMax().orElse(Double.POSITIVE_INFINITY);
        double lower = Math.min(rawMin, rawMax);
        double upper = Math.max(rawMin, rawMax);
        double lerpStart = fn.getMin().orElse(0.0D);
        double lerpEnd = fn.getMax().orElse(1.0D);
        double stepThreshold = fn.getMin().orElse(1.0D);
        CompiledDoublePredicate compiled = switch (op) {
            case CLAMP -> (src, inst) -> sanitize(Math.clamp(primary.eval(src, inst), lower, upper));
            case LERP -> (src, inst) -> {
                double t = Math.clamp(primary.eval(src, inst), 0.0D, 1.0D);
                return sanitize(lerpStart + (lerpEnd - lerpStart) * t);
            };
            case SMOOTHSTEP -> (src, inst) -> {
                double x = primary.eval(src, inst);
                if (approxEqual(lerpStart, lerpEnd)) {
                    return x >= lerpEnd ? 1.0D : 0.0D;
                }
                double t = Math.clamp((x - lerpStart) / (lerpEnd - lerpStart), 0.0D, 1.0D);
                return sanitize(t * t * (3.0D - 2.0D * t));
            };
            case NEGATE -> (src, inst) -> sanitize(-primary.eval(src, inst));
            case INVERSE -> (src, inst) -> {
                double a = primary.eval(src, inst);
                return Math.abs(a) <= EPSILON ? 0.0D : sanitize(1.0D / a);
            };
            case ABS -> (src, inst) -> sanitize(Math.abs(primary.eval(src, inst)));
            case SIGN -> (src, inst) -> {
                double a = primary.eval(src, inst);
                return approxEqual(a, 0.0D) ? 0.0D : sanitize(Math.signum(a));
            };
            case FLOOR -> (src, inst) -> sanitize(Math.floor(primary.eval(src, inst)));
            case CEIL -> (src, inst) -> sanitize(Math.ceil(primary.eval(src, inst)));
            case ROUND -> (src, inst) -> sanitize((double) Math.round(primary.eval(src, inst)));
            case SQRT -> (src, inst) -> sanitize(Math.sqrt(Math.max(0.0D, primary.eval(src, inst))));
            case LN -> (src, inst) -> {
                double a = primary.eval(src, inst);
                return a <= 0.0D ? 0.0D : sanitize(Math.log(a));
            };
            case EXP -> (src, inst) -> sanitize(Math.exp(primary.eval(src, inst)));
            case STEP -> (src, inst) -> {
                double a = primary.eval(src, inst);
                return (a > stepThreshold || approxEqual(a, stepThreshold)) ? 1.0D : 0.0D;
            };
            default -> CompiledDoublePredicate.constant(0.0D);
        };
        if (primary.isConstant()) {
            return CompiledDoublePredicate.constant(compiled.eval(null, null));
        }
        return compiled;
    }

    private static double sanitize(double v) {
        return (!Double.isFinite(v) || v == 0.0D) ? 0.0D : v;
    }

    private static CompiledBoolPredicate compileOneOf(List<BoolOperand> operands) {
        int constantTrues = 0;
        List<CompiledBoolPredicate> dynamic = new ArrayList<>(operands.size());
        for (BoolOperand op : operands) {
            CompiledBoolPredicate compiled = compileBoolOperand(op);
            if (compiled == CompiledBoolPredicate.ALWAYS_TRUE) {
                constantTrues++;
                if (constantTrues > 1) {
                    return CompiledBoolPredicate.ALWAYS_FALSE;
                }
            } else if (compiled != CompiledBoolPredicate.ALWAYS_FALSE) {
                dynamic.add(compiled);
            }
        }
        if (dynamic.isEmpty()) {
            return constantTrues == 1 ? CompiledBoolPredicate.ALWAYS_TRUE : CompiledBoolPredicate.ALWAYS_FALSE;
        }
        CompiledBoolPredicate[] arr = dynamic.toArray(CompiledBoolPredicate[]::new);
        int baseCount = constantTrues;
        return (src, inst) -> {
            int count = baseCount;
            for (CompiledBoolPredicate p : arr) {
                if (p.test(src, inst)) {
                    count++;
                    if (count > 1) {
                        return false;
                    }
                }
            }
            return count == 1;
        };
    }

    private static CompiledBoolPredicate compileNumberInRange(NumberInRangePredicate inRange) {
        CompiledDoublePredicate valPred = compileOperand(inRange.getPredicate());
        Optional<CompiledDoublePredicate> minPred = inRange.getMin().map(PredicateCompiler::compileOperand);
        Optional<CompiledDoublePredicate> maxPred = inRange.getMax().map(PredicateCompiler::compileOperand);

        boolean allConst = valPred.isConstant()
                && minPred.map(CompiledDoublePredicate::isConstant).orElse(true)
                && maxPred.map(CompiledDoublePredicate::isConstant).orElse(true);
        if (allConst) {
            return Boolean.TRUE.equals(inRange.check(null, null))
                    ? CompiledBoolPredicate.ALWAYS_TRUE
                    : CompiledBoolPredicate.ALWAYS_FALSE;
        }

        return (src, inst) -> {
            double v = valPred.eval(src, inst);
            if (!Double.isFinite(v)) {
                return false;
            }
            if (minPred.isPresent()) {
                double lower = minPred.get().eval(src, inst);
                if (!Double.isFinite(lower) || (v < lower && !approxEqual(v, lower))) {
                    return false;
                }
            }
            if (maxPred.isPresent()) {
                double upper = maxPred.get().eval(src, inst);
                if (!Double.isFinite(upper) || (v > upper && !approxEqual(v, upper))) {
                    return false;
                }
            }
            return true;
        };
    }

    private static CompiledBoolPredicate compileForEachBool(ForEachBoolPredicate forEachBool) {
        ForEachBoolPredicate.Mode mode = forEachBool.getMode();
        CompiledBoolPredicate filter = forEachBool.getFilter()
                .map(PredicateCompiler::compileBoolOperand)
                .orElse(CompiledBoolPredicate.ALWAYS_TRUE);
        CompiledBoolPredicate pred = compileBoolOperand(forEachBool.getPredicate());

        if (filter == CompiledBoolPredicate.ALWAYS_FALSE) {
            return (mode == ForEachBoolPredicate.Mode.ALL || mode == ForEachBoolPredicate.Mode.NONE)
                    ? CompiledBoolPredicate.ALWAYS_TRUE
                    : CompiledBoolPredicate.ALWAYS_FALSE;
        }

        return (src, inst) -> {
            if (src == null) {
                return mode == ForEachBoolPredicate.Mode.ALL || mode == ForEachBoolPredicate.Mode.NONE;
            }
            EcsEntityHolder holder = src.getDataSource(CoreDataSources.ECS_ENTITY_DATA_SOURCE.get());
            if (holder == null) {
                return mode == ForEachBoolPredicate.Mode.ALL || mode == ForEachBoolPredicate.Mode.NONE;
            }
            List<EcsEntityInstance> entities = List.copyOf(holder.getEcsEntities());
            int matchCount = 0;
            for (EcsEntityInstance candidate : entities) {
                if (!filter.test(src, candidate)) {
                    continue;
                }
                boolean passed = pred.test(src, candidate);
                switch (mode) {
                    case ANY -> {
                        if (passed) {
                            return true;
                        }
                    }
                    case ALL -> {
                        if (!passed) {
                            return false;
                        }
                    }
                    case NONE -> {
                        if (passed) {
                            return false;
                        }
                    }
                    case ONE -> {
                        if (passed) {
                            matchCount++;
                            if (matchCount > 1) {
                                return false;
                            }
                        }
                    }
                }
            }
            return switch (mode) {
                case ANY -> false;
                case ALL, NONE -> true;
                case ONE -> matchCount == 1;
            };
        };
    }

    private static CompiledDoublePredicate compileCountTrue(List<BoolOperand> operands) {
        int baseTrue = 0;
        List<CompiledBoolPredicate> dynamic = new ArrayList<>(operands.size());
        for (BoolOperand op : operands) {
            CompiledBoolPredicate compiled = compileBoolOperand(op);
            if (compiled == CompiledBoolPredicate.ALWAYS_TRUE) {
                baseTrue++;
            } else if (compiled != CompiledBoolPredicate.ALWAYS_FALSE) {
                dynamic.add(compiled);
            }
        }
        if (dynamic.isEmpty()) {
            return CompiledDoublePredicate.constant(baseTrue);
        }
        CompiledBoolPredicate[] arr = dynamic.toArray(CompiledBoolPredicate[]::new);
        int base = baseTrue;
        return (src, inst) -> {
            int count = base;
            for (CompiledBoolPredicate p : arr) {
                if (p.test(src, inst)) {
                    count++;
                }
            }
            return count;
        };
    }

    private static CompiledDoublePredicate compileForEachNumber(ForEachNumberPredicate forEachNum) {
        ForEachNumberPredicate.Mode mode = forEachNum.getMode();
        CompiledBoolPredicate filter = forEachNum.getFilter()
                .map(PredicateCompiler::compileBoolOperand)
                .orElse(CompiledBoolPredicate.ALWAYS_TRUE);
        CompiledDoublePredicate pred = compileOperand(forEachNum.getPredicate());

        if (filter == CompiledBoolPredicate.ALWAYS_FALSE) {
            return CompiledDoublePredicate.constant(0.0D);
        }

        return (src, inst) -> {
            if (src == null) {
                return 0.0D;
            }
            EcsEntityHolder holder = src.getDataSource(CoreDataSources.ECS_ENTITY_DATA_SOURCE.get());
            if (holder == null) {
                return 0.0D;
            }
            List<EcsEntityInstance> entities = List.copyOf(holder.getEcsEntities());
            int matched = 0;
            double acc = switch (mode) {
                case COUNT, SUM, AVG -> 0.0D;
                case PRODUCT -> 1.0D;
                case MIN -> Double.POSITIVE_INFINITY;
                case MAX -> Double.NEGATIVE_INFINITY;
            };
            for (EcsEntityInstance candidate : entities) {
                if (!filter.test(src, candidate)) {
                    continue;
                }
                matched++;
                if (mode == ForEachNumberPredicate.Mode.COUNT) {
                    acc += 1.0D;
                    continue;
                }
                double val = pred.eval(src, candidate);
                switch (mode) {
                    case SUM, AVG -> acc += val;
                    case PRODUCT -> acc *= val;
                    case MIN -> acc = Math.min(acc, val);
                    case MAX -> acc = Math.max(acc, val);
                    default -> {
                    }
                }
            }
            if (matched == 0) {
                return 0.0D;
            }
            return mode == ForEachNumberPredicate.Mode.AVG
                    ? sanitize(acc / matched)
                    : sanitize(acc);
        };
    }

}
