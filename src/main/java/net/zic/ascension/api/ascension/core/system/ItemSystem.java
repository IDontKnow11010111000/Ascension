package net.zic.ascension.api.ascension.core.system;

import net.minecraft.world.item.*;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;

/**
 * The System new systems that have to do with items need to implement, and add
 * themselfs to the list in
 * {@link net.zic.ascension.impl.core.system.BaseItemSystem}
 */
public interface ItemSystem {
    abstract void onRegister(Item.Properties properties, EcsEntityInstance entity);
}
