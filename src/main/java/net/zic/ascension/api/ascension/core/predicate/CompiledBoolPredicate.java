package net.zic.ascension.api.ascension.core.predicate;

import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import org.jspecify.annotations.Nullable;

@FunctionalInterface
public interface CompiledBoolPredicate {
    CompiledBoolPredicate ALWAYS_TRUE = (source, instance) -> true;
    CompiledBoolPredicate ALWAYS_FALSE = (source, instance) -> false;

    boolean test(OriginSource source, @Nullable EcsEntityInstance instance);

    default boolean isConstant() {
        return this == ALWAYS_TRUE || this == ALWAYS_FALSE;
    }
}
