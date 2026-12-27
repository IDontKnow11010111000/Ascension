package net.zic.ascension.common.item;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.zic.ascension.impl.core.system.AscensionSystems;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

public class EcsItem extends Item {
    private Identifier ecsEntityId;

    public EcsItem(Properties properties, Identifier ecsEntityId) {
        super(properties);
        this.ecsEntityId = ecsEntityId;
    }

    public Identifier getEcsEntityId() {
        return ecsEntityId;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        return AscensionSystems.ItemSystems.BASE_ITEM_SYSTEM.onUse(level, player, hand);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
            Consumer<Component> lines, TooltipFlag flag) {
        AscensionSystems.ItemSystems.BASE_ITEM_SYSTEM.appendHoverText(stack, context, display, lines, flag);
    }
}
