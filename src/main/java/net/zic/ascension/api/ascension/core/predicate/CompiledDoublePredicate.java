package net.zic.ascension.api.ascension.core.predicate;

import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import org.jspecify.annotations.Nullable;

@FunctionalInterface
public interface CompiledDoublePredicate {
    double eval(OriginSource source, @Nullable EcsEntityInstance instance);

    default boolean isConstant() {
        return this instanceof Constant;
    }

    default double constantValue() {
        return ((Constant) this).value;
    }

    static CompiledDoublePredicate constant(double value) {
        if (!Double.isFinite(value) || value == 0.0D) {
            return new Constant(0.0D);
        }
        return new Constant(value);
    }

    final class Constant implements CompiledDoublePredicate {
        public final double value;

        private Constant(double value) {
            this.value = value;
        }

        @Override
        public double eval(OriginSource source, @Nullable EcsEntityInstance instance) {
            return value;
        }
    }
}
