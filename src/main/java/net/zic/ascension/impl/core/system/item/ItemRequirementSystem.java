package net.zic.ascension.impl.core.system.item;

import net.minecraft.resources.Identifier;
import net.zic.ascension.api.ascension.core.system.ItemSystem;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.zic.ascension.api.ascension.core.source.AscensionOriginSourceHelper;
import net.zic.ascension.common.item.EcsItem;
import net.zic.ascension.api.ascension.core.EcsRegistries;
import net.zic.ascension.impl.core.component.item.ItemRequirementComponent;

import java.util.Optional;

/**
 * The system which handles possibly not allowing items to be used
 */
public final class ItemRequirementSystem implements ItemSystem {
    @Override
    public Optional<InteractionResult> onUse(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            return Optional.empty();
        }
        ItemStack stack = player.getItemInHand(hand);

        Identifier id = ((EcsItem) stack.getItem()).getEcsEntityId();

        if (EcsRegistries.FINALIZED_ENTITIES.get(id) != null
                && EcsRegistries.FINALIZED_ENTITIES.get(id).getComponent(ItemRequirementComponent.class).isPresent()
                && EcsRegistries.FINALIZED_ENTITIES.get(id).getComponent(ItemRequirementComponent.class).get()
                        .check(AscensionOriginSourceHelper.getEntitySource(player), null)) {
            return Optional.empty();
        } else {
            return Optional.of(InteractionResult.FAIL);
        }
    }
}
