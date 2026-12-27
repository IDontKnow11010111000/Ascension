package net.zic.ascension.impl.core.component.item;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.zic.ascension.impl.core.component.BaseComponent;
import net.zic.ascension.api.tooltip.AscensionItemTooltipDefinition;
import net.minecraft.resources.Identifier;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.RegisterEcsComponent;

import java.util.Optional;

/**
 * The Tooltip component which just holds a type of item tooltip
 */
@RegisterEcsComponent
public class TooltipComponent extends BaseComponent {
    private final AscensionItemTooltipDefinition itemTooltip;
    private final String nameKey;
    private final String descriptionKey;
    private final Identifier id;

    public TooltipComponent(AscensionItemTooltipDefinition itemTooltip, String nameKey,
            String descriptionKey, Identifier id) {
        this.itemTooltip = itemTooltip;
        this.nameKey = nameKey;
        this.descriptionKey = descriptionKey;
        this.id = id;
    }

    public AscensionItemTooltipDefinition getItemTooltip() {
        return itemTooltip;
    }

    public String getNameKey() {
        return nameKey;
    }

    public String getDescriptionKey() {
        return descriptionKey;
    }

    public Identifier getId() {
        return id;
    }

    @Override
    public MapCodec<TooltipComponent> codec() {
        return getCodec();
    }

    public static MapCodec<TooltipComponent> getCodec() {
        return RecordCodecBuilder.<TooltipComponent>mapCodec(instance -> instance.group(
                AscensionItemTooltipDefinition.CODEC.fieldOf("tooltip").forGetter(TooltipComponent::getItemTooltip),
                Codec.STRING.fieldOf("name").forGetter(TooltipComponent::getNameKey),
                Codec.STRING.fieldOf("description").forGetter(TooltipComponent::getDescriptionKey),
                Identifier.CODEC.fieldOf("id").forGetter(TooltipComponent::getId))
                .apply(instance, TooltipComponent::new));
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, TooltipComponent> streamCodec() {
        return StreamCodec.composite(ByteBufCodecs.fromCodec(AscensionItemTooltipDefinition.CODEC),
                TooltipComponent::getItemTooltip,
                ByteBufCodecs.STRING_UTF8, TooltipComponent::getNameKey,
                ByteBufCodecs.STRING_UTF8, TooltipComponent::getDescriptionKey,
                Identifier.STREAM_CODEC, TooltipComponent::getId,
                TooltipComponent::new).cast();
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "item/tooltip_component");
    }
}
