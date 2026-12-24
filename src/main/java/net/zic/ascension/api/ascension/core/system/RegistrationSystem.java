package net.zic.ascension.api.ascension.core.system;

import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntity;
import net.minecraft.resources.Identifier;

/**
 * Systems which do things when the EcsComponent is registered.
 * The main example is registering items/entities (and doing so in the right
 * order)
 */
public interface RegistrationSystem extends EcsSystem {
    /**
     * Should not mutate {@code event}
     */
    abstract void onRegister(Identifier name, EcsEntity value);
}
