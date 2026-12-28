package net.zic.ascension.impl.core.system;

import net.minecraft.resources.Identifier;
import net.zic.ascension.api.ascension.core.SystemRegistry;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntity;
import net.zic.ascension.impl.core.component.RegistrationComponent;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.impl.core.component.item.ItemComponent;

import java.util.Optional;

/**
 * The system which handles properly ordering the registeries of blocks,
 * entities, and items
 */
public class BaseRegistrationSystem {

    /**
     * For one RegistrationComponent, runs the mentioned systems. Which component
     * this is (if there are several) is unspecified. Don't do that, put it all into
     * one
     */
    public static void onRegister(Identifier name, EcsEntity source) {
        if (name == null || source == null) {
            return;
        }
        Optional<RegistrationComponent> component = source.getComponent(RegistrationComponent.class);
        AscensionCraft.LOGGER.error("POTATO onRegister: name={}, regComp={}, itemComp={}, systems={}",
                name,
                source.getComponent(RegistrationComponent.class),
                source.getComponent(ItemComponent.class),
                SystemRegistry.REGISTRATION_SYSTEMS.keySet());

        if (component.isPresent()) {
            component.get().getRegistrationOrder().forEach(id -> {
                var system = SystemRegistry.safeAccess(SystemRegistry.REGISTRATION_SYSTEMS, id);
                if (system == null) {
                    AscensionCraft.LOGGER.error("Missing or nonexistant registration system: " + id);
                } else {
                    system.onRegister(name, source);
                }
            });
        }
    }
}
