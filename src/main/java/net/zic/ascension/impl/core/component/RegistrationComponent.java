package net.zic.ascension.impl.core.component;

import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;
import net.zic.ascension.api.ascension.datapack.component.EcsComponentType;
import net.zic.ascension.impl.datapack.component.RegistrationComponentType;
import net.zic.ascension.impl.datapack.component.NameComponentType;

import java.util.List;

/**
 * The base componet type, which contains things all components share
 */
public class RegistrationComponent
        extends BaseComponent {
    private final List<Identifier> registrationOrder;

    public RegistrationComponent(List<Identifier> registrationOrder) {
        this.registrationOrder = registrationOrder;
    }

    public List<Identifier> getRegistrationOrder() {
        return registrationOrder;
    }

    @Override
    public EcsComponentType getType() {
        return new RegistrationComponentType();
    }
}
