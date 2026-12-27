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
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityHolder;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;

import java.util.Optional;
import java.util.Set;

/**
 * The system which handles granting EcsEntities to self when used
 *
 * TODO: also transfer state from the item? no? that's seperate, no?
 */
public final class TransferSystem implements ItemSystem {
    @Override
    public Optional<InteractionResult> onUse(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            return Optional.empty();
        }
        ItemStack stack = player.getItemInHand(hand);

        Identifier transferId = ((EcsItem) stack.getItem()).getEcsEntityId();

        if (AscensionOriginSourceHelper
                .addEcsEntity(AscensionOriginSourceHelper.getEntitySource(player), transferId)) {
            return Optional.empty();
        } else {
            return Optional.of(InteractionResult.FAIL);
        }
    }
}
