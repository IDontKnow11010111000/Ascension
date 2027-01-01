package net.zic.ascension.client.color.block;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.predicate.PredicateCompiler;
import net.zic.ascension.api.ascension.core.predicate.CompiledDoublePredicate;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.ascension.core.source.AscensionOriginSourceHelper;
import net.zic.ascension.impl.core.predicate.Operand;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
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

    Codec<BlockNumberProvider> CODEC = Codec.either(Codec.DOUBLE, DISPATCH_CODEC).xmap(
            either -> either.map(Constant::new, provider -> provider),
            provider -> provider instanceof Constant c ? Either.left(c.value()) : Either.right(provider));

    static void bootstrap() {
        REGISTRY.put(AscensionCraft.prefix("constant"), Constant.MAP_CODEC);
        REGISTRY.put(AscensionCraft.prefix("state_property"), StateProperty.MAP_CODEC);
        REGISTRY.put(AscensionCraft.prefix("block_entity_predicate"), BlockEntityPredicate.MAP_CODEC);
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

    record StateProperty(
            String property,
            boolean normalize,
            Optional<Double> max) implements BlockNumberProvider {
        public static final MapCodec<StateProperty> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.STRING.fieldOf("property").forGetter(StateProperty::property),
                Codec.BOOL.optionalFieldOf("normalize", true).forGetter(StateProperty::normalize),
                Codec.DOUBLE.optionalFieldOf("max").forGetter(StateProperty::max)).apply(i, StateProperty::new));

        @Override
        public double evaluate(BlockState state, @Nullable BlockAndTintGetter level, @Nullable BlockPos pos) {
            Property<?> prop = state.getBlock().getStateDefinition().getProperty(property);
            if (prop instanceof IntegerProperty intProp) {
                int val = state.getValue(intProp);
                if (!normalize) {
                    return val;
                }
                double upper = max.orElseGet(() -> (double) intProp.getPossibleValues().stream()
                        .mapToInt(Integer::intValue)
                        .max()
                        .orElse(1));
                return upper <= 1e-9 ? 0.0D : val / upper;
            }
            if (prop instanceof BooleanProperty boolProp) {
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
}
