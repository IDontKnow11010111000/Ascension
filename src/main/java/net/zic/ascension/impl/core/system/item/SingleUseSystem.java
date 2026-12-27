package net.zic.ascension.impl.core.system.item;

import net.zic.ascension.api.ascension.core.system.ItemSystem;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.Optional;

/**
 * An ItemSystem which will only delete the item used when it is called (order
 * this after your other systems)
 */
public final class SingleUseSystem implements ItemSystem {
    @Override
    public Optional<InteractionResult> onUse(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            return Optional.of(InteractionResult.PASS);
        }

        ItemStack stack = player.getItemInHand(hand);
        stack.shrink(1);
        return Optional.of(InteractionResult.SUCCESS_SERVER.heldItemTransformedTo(stack));
    }
}
