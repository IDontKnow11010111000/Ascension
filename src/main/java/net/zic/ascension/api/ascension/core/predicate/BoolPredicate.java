package net.zic.ascension.api.ascension.core.predicate;

import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;

/**
 * A predicate which can return true or false when evaluated. It *must* be used
 * together with a list of events that cause it's conditions to change...
 * Or, I'll just make a function which recursivly computes that :shrug:
 */
public interface BoolPredicate extends EcsPredicate {
    Boolean check(OriginSource source, EcsEntityInstance self);
}
