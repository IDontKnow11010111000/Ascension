package net.zic.ascension.client.color.block;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.predicate.CompiledDoublePredicate;
import net.zic.ascension.api.ascension.core.predicate.PredicateCompiler;
import net.zic.ascension.api.ascension.core.source.AscensionOriginSourceHelper;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.impl.core.predicate.NumberComparisonPredicate;
import net.zic.ascension.impl.core.predicate.NumberFunctionPredicate;
import net.zic.ascension.impl.core.predicate.Operand;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface BlockNumberProvider {

    double evaluate(BlockState state, @Nullable BlockAndTintGetter level, @Nullable BlockPos pos);

    MapCodec<? extends BlockNumberProvider> type();

    Map<Identifier, MapCodec<? extends BlockNumberProvider>> REGISTRY = new HashMap<>();

    Codec<BlockNumberProvider> DISPATCH_CODEC = Identifier.CODEC.dispatch(
            provider -> REGISTRY.entrySet().stream()
                    .filter(e -> e.getValue().equals(provider.type()))
                    .map(Map.Entry::getKey)
                    .findFirst()
                    .orElseThrow(),
            id -> REGISTRY.get(id));

    Codec<BlockNumberProvider> CODEC = Codec.lazyInitialized(() -> Codec.either(Codec.DOUBLE, DISPATCH_CODEC).xmap(
            either -> either.map(Constant::new, provider -> provider),
            provider -> provider instanceof Constant c ? Either.left(c.value()) : Either.right(provider)));

    static void bootstrap() {
        REGISTRY.put(AscensionCraft.prefix("constant"), Constant.MAP_CODEC);
        REGISTRY.put(AscensionCraft.prefix("state_property"), StateProperty.MAP_CODEC);
        REGISTRY.put(AscensionCraft.prefix("block_entity_predicate"), BlockEntityPredicate.MAP_CODEC);
        REGISTRY.put(AscensionCraft.prefix("number_function"), NumberFunction.MAP_CODEC);
    }

    record Constant(double value) implements BlockNumberProvider {
        public static final MapCodec<Constant> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.DOUBLE.fieldOf("value").forGetter(Constant::value)).apply(i, Constant::new));

        @Override
        public double evaluate(BlockState state, @Nullable BlockAndTintGetter level, @Nullable BlockPos pos) {
            return Double.isFinite(value) ? value : 0.0D;
        }

        @Override
        public MapCodec<? extends BlockNumberProvider> type() {
            return MAP_CODEC;
        }
    }

    final class StateProperty implements BlockNumberProvider {
        public static final MapCodec<StateProperty> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.STRING.fieldOf("property").forGetter(StateProperty::property),
                Codec.BOOL.optionalFieldOf("normalize", true).forGetter(StateProperty::normalize),
                Codec.DOUBLE.optionalFieldOf("max").forGetter(StateProperty::max)).apply(i, StateProperty::new));

        private record CachedLookup(Block block, @Nullable Property<?> prop, double upper) {
        }

        private final String property;
        private final boolean normalize;
        private final Optional<Double> max;
        private volatile @Nullable CachedLookup cache;

        public StateProperty(String property, boolean normalize, Optional<Double> max) {
            this.property = property;
            this.normalize = normalize;
            this.max = max;
        }

        public String property() {
            return property;
        }

        public boolean normalize() {
            return normalize;
        }

        public Optional<Double> max() {
            return max;
        }

        private CachedLookup resolveLookup(Block block) {
            CachedLookup current = cache;
            if (current != null && current.block == block) {
                return current;
            }
            Property<?> prop = block.getStateDefinition().getProperty(property);
            double upper = 1.0D;
            if (prop instanceof IntegerProperty intProp && normalize) {
                if (max.isPresent()) {
                    upper = max.get();
                } else {
                    int maxVal = 0;
                    for (int v : intProp.getPossibleValues()) {
                        if (v > maxVal) {
                            maxVal = v;
                        }
                    }
                    upper = maxVal;
                }
            }
            CachedLookup created = new CachedLookup(block, prop, upper);
            cache = created;
            return created;
        }

        @Override
        public double evaluate(BlockState state, @Nullable BlockAndTintGetter level, @Nullable BlockPos pos) {
            CachedLookup lookup = resolveLookup(state.getBlock());
            if (lookup.prop instanceof IntegerProperty intProp) {
                int val = state.getValue(intProp);
                if (!normalize) {
                    return val;
                }
                return lookup.upper <= 1e-9 ? 0.0D : val / lookup.upper;
            }
            if (lookup.prop instanceof BooleanProperty boolProp) {
                return state.getValue(boolProp) ? 1.0D : 0.0D;
            }
            return 0.0D;
        }

        @Override
        public MapCodec<? extends BlockNumberProvider> type() {
            return MAP_CODEC;
        }
    }

    record BlockEntityPredicate(
            Operand predicate,
            CompiledDoublePredicate compiled) implements BlockNumberProvider {
        public BlockEntityPredicate(Operand predicate) {
            this(predicate, PredicateCompiler.compileOperand(predicate));
        }

        public static final MapCodec<BlockEntityPredicate> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Operand.CODEC.fieldOf("predicate").forGetter(BlockEntityPredicate::predicate))
                .apply(i, BlockEntityPredicate::new));

        @Override
        public double evaluate(BlockState state, @Nullable BlockAndTintGetter level, @Nullable BlockPos pos) {
            if (level == null || pos == null) {
                return 0.0D;
            }
            BlockEntity be = level.getBlockEntity(pos);
            if (be == null) {
                return 0.0D;
            }
            OriginSource source = AscensionOriginSourceHelper.getBlockEntitySource(be);
            return compiled.eval(source, null);
        }

        @Override
        public MapCodec<? extends BlockNumberProvider> type() {
            return MAP_CODEC;
        }
    }

    record NumberFunction(
            NumberFunctionPredicate.Operation op,
            Optional<BlockNumberProvider> predicate,
            Optional<List<BlockNumberProvider>> predicates,
            Optional<BlockNumberProvider> right,
            Optional<Double> min,
            Optional<Double> max) implements BlockNumberProvider {

        public static final MapCodec<NumberFunction> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                NumberFunctionPredicate.Operation.CODEC.fieldOf("op").forGetter(NumberFunction::op),
                BlockNumberProvider.CODEC.optionalFieldOf("predicate").forGetter(NumberFunction::predicate),
                BlockNumberProvider.CODEC.listOf().optionalFieldOf("predicates").forGetter(NumberFunction::predicates),
                BlockNumberProvider.CODEC.optionalFieldOf("right").forGetter(NumberFunction::right),
                Codec.DOUBLE.optionalFieldOf("min").forGetter(NumberFunction::min),
                Codec.DOUBLE.optionalFieldOf("max").forGetter(NumberFunction::max))
                .apply(i, NumberFunction::new));

        private static double sanitize(double value) {
            return Double.isFinite(value) ? value : 0.0D;
        }

        @Override
        public double evaluate(BlockState state, @Nullable BlockAndTintGetter level, @Nullable BlockPos pos) {
            return switch (op) {
                case ADD -> {
                    boolean any = false;
                    double sum = 0.0D;
                    if (predicate.isPresent()) {
                        sum += predicate.get().evaluate(state, level, pos);
                        any = true;
                    }
                    if (predicates.isPresent()) {
                        List<BlockNumberProvider> list = predicates.get();
                        for (int i = 0, n = list.size(); i < n; i++) {
                            sum += list.get(i).evaluate(state, level, pos);
                            any = true;
                        }
                    }
                    if (right.isPresent()) {
                        sum += right.get().evaluate(state, level, pos);
                        any = true;
                    }
                    yield any ? sanitize(sum) : 0.0D;
                }
                case MULTIPLY -> {
                    boolean any = false;
                    double prod = 1.0D;
                    if (predicate.isPresent()) {
                        prod *= predicate.get().evaluate(state, level, pos);
                        any = true;
                    }
                    if (predicates.isPresent()) {
                        List<BlockNumberProvider> list = predicates.get();
                        for (int i = 0, n = list.size(); i < n; i++) {
                            prod *= list.get(i).evaluate(state, level, pos);
                            any = true;
                        }
                    }
                    if (right.isPresent()) {
                        prod *= right.get().evaluate(state, level, pos);
                        any = true;
                    }
                    yield any ? sanitize(prod) : 0.0D;
                }
                case MIN -> {
                    boolean any = false;
                    double best = Double.POSITIVE_INFINITY;
                    if (predicate.isPresent()) {
                        best = Math.min(best, predicate.get().evaluate(state, level, pos));
                        any = true;
                    }
                    if (predicates.isPresent()) {
                        List<BlockNumberProvider> list = predicates.get();
                        for (int i = 0, n = list.size(); i < n; i++) {
                            best = Math.min(best, list.get(i).evaluate(state, level, pos));
                            any = true;
                        }
                    }
                    if (right.isPresent()) {
                        best = Math.min(best, right.get().evaluate(state, level, pos));
                        any = true;
                    }
                    yield any ? sanitize(best) : 0.0D;
                }
                case MAX -> {
                    boolean any = false;
                    double best = Double.NEGATIVE_INFINITY;
                    if (predicate.isPresent()) {
                        best = Math.max(best, predicate.get().evaluate(state, level, pos));
                        any = true;
                    }
                    if (predicates.isPresent()) {
                        List<BlockNumberProvider> list = predicates.get();
                        for (int i = 0, n = list.size(); i < n; i++) {
                            best = Math.max(best, list.get(i).evaluate(state, level, pos));
                            any = true;
                        }
                    }
                    if (right.isPresent()) {
                        best = Math.max(best, right.get().evaluate(state, level, pos));
                        any = true;
                    }
                    yield any ? sanitize(best) : 0.0D;
                }
                case SUBTRACT -> {
                    if (predicate.isEmpty() || right.isEmpty())
                        yield 0.0D;
                    yield sanitize(
                            predicate.get().evaluate(state, level, pos) - right.get().evaluate(state, level, pos));
                }
                case DIVIDE -> {
                    if (predicate.isEmpty() || right.isEmpty())
                        yield 0.0D;
                    double denom = right.get().evaluate(state, level, pos);
                    yield Math.abs(denom) <= 1e-12 ? 0.0D
                            : sanitize(predicate.get().evaluate(state, level, pos) / denom);
                }
                case MOD -> {
                    if (predicate.isEmpty() || right.isEmpty())
                        yield 0.0D;
                    double denom = right.get().evaluate(state, level, pos);
                    yield Math.abs(denom) <= 1e-12 ? 0.0D
                            : sanitize(predicate.get().evaluate(state, level, pos) % denom);
                }
                case POW -> {
                    if (predicate.isEmpty() || right.isEmpty())
                        yield 0.0D;
                    yield sanitize(Math.pow(predicate.get().evaluate(state, level, pos),
                            right.get().evaluate(state, level, pos)));
                }
                case LOG -> {
                    if (predicate.isEmpty() || right.isEmpty())
                        yield 0.0D;
                    double value = predicate.get().evaluate(state, level, pos);
                    double base = right.get().evaluate(state, level, pos);
                    if (value <= 0.0D || base <= 0.0D || NumberComparisonPredicate.approxEquals(base, 1.0D)) {
                        yield 0.0D;
                    }
                    yield sanitize(Math.log(value) / Math.log(base));
                }
                case CLAMP -> {
                    if (predicate.isEmpty())
                        yield 0.0D;
                    double a = predicate.get().evaluate(state, level, pos);
                    double rawMin = min.orElse(Double.NEGATIVE_INFINITY);
                    double rawMax = max.orElse(Double.POSITIVE_INFINITY);
                    double lower = Math.min(rawMin, rawMax);
                    double upper = Math.max(rawMin, rawMax);
                    yield sanitize(Math.max(lower, Math.min(upper, a)));
                }
                case LERP -> {
                    if (predicate.isEmpty())
                        yield 0.0D;
                    double t = Math.clamp(predicate.get().evaluate(state, level, pos), 0.0D, 1.0D);
                    double start = min.orElse(0.0D);
                    double end = max.orElse(1.0D);
                    yield sanitize(start + (end - start) * t);
                }
                case SMOOTHSTEP -> {
                    if (predicate.isEmpty())
                        yield 0.0D;
                    double x = predicate.get().evaluate(state, level, pos);
                    double edge0 = min.orElse(0.0D);
                    double edge1 = max.orElse(1.0D);
                    if (NumberComparisonPredicate.approxEquals(edge0, edge1)) {
                        yield x >= edge1 ? 1.0D : 0.0D;
                    }
                    double t = Math.clamp((x - edge0) / (edge1 - edge0), 0.0D, 1.0D);
                    yield sanitize(t * t * (3.0D - 2.0D * t));
                }
                case NEGATE -> predicate.isPresent() ? sanitize(-predicate.get().evaluate(state, level, pos)) : 0.0D;
                case INVERSE -> {
                    if (predicate.isEmpty())
                        yield 0.0D;
                    double a = predicate.get().evaluate(state, level, pos);
                    yield Math.abs(a) <= 1e-12 ? 0.0D : sanitize(1.0D / a);
                }
                case ABS ->
                    predicate.isPresent() ? sanitize(Math.abs(predicate.get().evaluate(state, level, pos))) : 0.0D;
                case SIGN -> {
                    if (predicate.isEmpty())
                        yield 0.0D;
                    double a = predicate.get().evaluate(state, level, pos);
                    yield NumberComparisonPredicate.approxEquals(a, 0.0D) ? 0.0D : sanitize(Math.signum(a));
                }
                case FLOOR ->
                    predicate.isPresent() ? sanitize(Math.floor(predicate.get().evaluate(state, level, pos))) : 0.0D;
                case CEIL ->
                    predicate.isPresent() ? sanitize(Math.ceil(predicate.get().evaluate(state, level, pos))) : 0.0D;
                case ROUND ->
                    predicate.isPresent() ? sanitize((double) Math.round(predicate.get().evaluate(state, level, pos)))
                            : 0.0D;
                case SQRT -> predicate.isPresent()
                        ? sanitize(Math.sqrt(Math.max(0.0D, predicate.get().evaluate(state, level, pos))))
                        : 0.0D;
                case LN -> {
                    if (predicate.isEmpty())
                        yield 0.0D;
                    double a = predicate.get().evaluate(state, level, pos);
                    yield a <= 0.0D ? 0.0D : sanitize(Math.log(a));
                }
                case EXP ->
                    predicate.isPresent() ? sanitize(Math.exp(predicate.get().evaluate(state, level, pos))) : 0.0D;
                case STEP -> {
                    if (predicate.isEmpty())
                        yield 0.0D;
                    double a = predicate.get().evaluate(state, level, pos);
                    double threshold = min.orElse(1.0D);
                    yield (a > threshold || NumberComparisonPredicate.approxEquals(a, threshold)) ? 1.0D : 0.0D;
                }
            };
        }

        @Override
        public MapCodec<? extends BlockNumberProvider> type() {
            return MAP_CODEC;
        }
    }
}
