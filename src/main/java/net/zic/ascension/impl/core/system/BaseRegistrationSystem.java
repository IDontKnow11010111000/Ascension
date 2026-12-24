package net.zic.ascension.impl.core.system;

import net.minecraft.resources.Identifier;
import net.zic.ascension.api.ascension.core.SystemRegistry;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntity;
import net.zic.ascension.api.ascension.core.component.EcsComponent;
import net.zic.ascension.impl.core.component.RegistrationComponent;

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
        if (!source.getComponents().stream().anyMatch(c -> c instanceof RegistrationComponent)) {
            return;
        }

        for (EcsComponent<?> component : source.getComponents()) {
            if (component instanceof RegistrationComponent) {
                ((RegistrationComponent) component).getRegistrationOrder().forEach(id -> {
                    SystemRegistry.safeAccess(SystemRegistry.REGISTRATION_SYSTEMS, id).onRegister(name, source);
                });

                return;
            }
        }
    }
}
