
package net.zic.ascension.impl.datapack.component;

import com.mojang.serialization.MapCodec;
import net.zic.ascension.AscensionCraft;
import net.minecraft.resources.Identifier;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.chat.ComponentSerialization;
import net.zic.ascension.api.ascension.datapack.component.EcsComponentType;
import net.zic.ascension.impl.core.component.NameComponent;

public class NameComponentType extends EcsComponentType {
    @Override
    public Identifier asIdentifier() {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "name_component");
    }

    @Override
    public MapCodec<NameComponent> codec() {
        return RecordCodecBuilder
                .<NameComponent>mapCodec(
                        instance -> instance.group(
                                ComponentSerialization.CODEC.fieldOf("name")
                                        .forGetter(component -> component.getName()),
                                ComponentSerialization.CODEC.fieldOf("description")
                                        .forGetter(component -> component.getDescription()))
                                .apply(instance, NameComponent::new));
    }
}
