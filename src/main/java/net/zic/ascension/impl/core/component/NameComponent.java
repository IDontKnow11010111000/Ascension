
package net.zic.ascension.impl.core.component;

import net.minecraft.network.chat.ComponentSerialization;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.RegisterEcsComponent;

/**
 * The base componet type, which contains things all components share
 */
@RegisterEcsComponent
public class NameComponent
        extends BaseComponent {
    private final Component name;
    private final Component description;

    public NameComponent(Component name, Component description) {
        this.name = name;
        this.description = description;
    }

    public Component getName() {
        return name;
    }

    public Component getDescription() {
        return description;
    }

    @Override
    public MapCodec<NameComponent> codec() {
        return getCodec();
    }

    public static MapCodec<NameComponent> getCodec() {
        return RecordCodecBuilder
                .<NameComponent>mapCodec(
                        instance -> instance.group(
                                ComponentSerialization.CODEC.fieldOf("name")
                                        .forGetter(component -> component.getName()),
                                ComponentSerialization.CODEC.fieldOf("description")
                                        .forGetter(component -> component.getDescription()))
                                .apply(instance, NameComponent::new));
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "name_component");
    }
}
