package net.zic.ascension.api.ascension.core.system;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntity;

import java.util.Optional;

/**
 * The System new systems that have to do with items need to implement, and add
 * themselfs to the list in
 * {@link net.zic.ascension.impl.core.system.BaseItemSystem}
 */
public interface ItemSystem extends EcsSystem {
    default void onRegister(Item.Properties properties, EcsEntity entity) {
    }

    default Optional<InteractionResult> onUse(Level level, Player player, InteractionHand hand) {
        return Optional.of(InteractionResult.PASS);
    }
}
