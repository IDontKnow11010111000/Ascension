
package net.zic.ascension.impl.core.component;

import net.minecraft.network.chat.Component;
import net.zic.ascension.api.ascension.datapack.component.EcsComponentType;
import net.zic.ascension.impl.datapack.component.NameComponentType;

/**
 * The base componet type, which contains things all components share
 */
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
    public EcsComponentType getType() {
        return new NameComponentType();
    }
}
