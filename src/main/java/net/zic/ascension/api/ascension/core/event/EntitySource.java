package net.zic.ascension.api.ascension.core.event;

import net.minecraft.world.entity.Entity;

/**
 * An EventSource that comes from an Entity (living or otherwise)
 */
public class EntitySource /* implements EventSource */ {
    private final Entity entity;

    public EntitySource(Entity entity) {
        this.entity = entity;
    }

    public Entity getEntity() {
        return entity;
    }
}
