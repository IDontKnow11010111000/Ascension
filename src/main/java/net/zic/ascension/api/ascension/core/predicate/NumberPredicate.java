package net.zic.ascension.api.ascension.core.predicate;

import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;

/**
 * A predicate which evaluates to a count/number. Can nest in other predicates,
 * use
 * CountEqPredicate, CountGeqPredicate, and CountLeqPredicate
 */
public interface NumberPredicate extends EcsPredicate {
    Number check(OriginSource source, EcsEntityInstance self);
}
