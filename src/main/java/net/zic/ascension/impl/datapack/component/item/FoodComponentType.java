package net.zic.ascension.impl.datapack.component.item;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.Codec;
import net.zic.ascension.AscensionCraft;
import net.minecraft.resources.Identifier;
import net.zic.ascension.api.ascension.datapack.component.EcsComponentType;
import net.zic.ascension.impl.core.component.item.FoodComponent;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public class FoodComponentType extends EcsComponentType {
    public static Identifier IDENTIFIER = Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID,
            "item/food_component");

    @Override
    public MapCodec<FoodComponent> codec() {
        return RecordCodecBuilder.<FoodComponent>mapCodec(instance -> instance.group(
                Codec.INT.fieldOf("nutrition").forGetter(FoodComponent::getNutrition),
                Codec.FLOAT.fieldOf("saturation_modifier").forGetter(FoodComponent::getSaturationModifier),
                Codec.BOOL.fieldOf("always_edible").forGetter(FoodComponent::getAlwaysEdible))
                .apply(instance, FoodComponent::new));
    }
}
