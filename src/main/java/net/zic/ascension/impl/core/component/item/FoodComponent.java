package net.zic.ascension.impl.core.component.item;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.codec.ByteBufCodecs;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.zic.ascension.impl.core.component.BaseComponent;
import net.minecraft.resources.Identifier;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.RegisterEcsComponent;

/**
 * The Tooltip component which just holds a type of item tooltip
 */
@RegisterEcsComponent
public class FoodComponent extends BaseComponent {
    private final int nutrition;
    private final float saturationModifier;
    private final boolean alwaysEdible;

    public FoodComponent(
            int nutrition,
            float saturationModifier,
            boolean alwaysEdible) {
        this.nutrition = nutrition;
        this.saturationModifier = saturationModifier;
        this.alwaysEdible = alwaysEdible;
    }

    public int getNutrition() {
        return nutrition;
    }

    public float getSaturationModifier() {
        return saturationModifier;
    }

    public boolean getAlwaysEdible() {
        return alwaysEdible;
    }

    @Override
    public MapCodec<FoodComponent> codec() {
        return getCodec();
    }

    public static MapCodec<FoodComponent> getCodec() {
        return RecordCodecBuilder.<FoodComponent>mapCodec(instance -> instance.group(
                Codec.INT.fieldOf("nutrition").forGetter(FoodComponent::getNutrition),
                Codec.FLOAT.fieldOf("saturation_modifier").forGetter(FoodComponent::getSaturationModifier),
                Codec.BOOL.fieldOf("always_edible").forGetter(FoodComponent::getAlwaysEdible))
                .apply(instance, FoodComponent::new));
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, FoodComponent> streamCodec() {
        return StreamCodec.composite(ByteBufCodecs.INT, FoodComponent::getNutrition, ByteBufCodecs.FLOAT,
                FoodComponent::getSaturationModifier, ByteBufCodecs.BOOL, FoodComponent::getAlwaysEdible,
                FoodComponent::new).cast();
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "item/food_component");
    }
}
