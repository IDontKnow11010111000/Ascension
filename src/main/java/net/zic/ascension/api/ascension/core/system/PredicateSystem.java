package net.zic.ascension.api.ascension.core.system;

import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.rpg_engine.source.OriginSource;

import java.util.List;
import java.util.ArrayList;

/**
 * All systems which handle predicates should implement this, and register
 * themselfs
 */
public interface PredicateSystem extends EcsSystem {
    // TODO: make this a SystemRegistry
    public static List<PredicateSystem> PREDICATE_SYSTEMS = new ArrayList<>();

    public static void registerSystem(PredicateSystem type) {
        PREDICATE_SYSTEMS.add(type);
    }

    void check(OriginSource source, EcsEntityInstance instance);
}
