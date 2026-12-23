package net.zic.ascension.impl.core.system;

import net.zic.ascension.impl.core.event.RegisteredEvent;
import net.zic.ascension.api.ascension.core.system.RegistrationSystem;
import net.zic.ascension.api.ascension.core.SystemRegistry;
import net.neoforged.fml.common.EventBusSubscriber;
import net.zic.ascension.AscensionCraft;
import net.neoforged.bus.api.SubscribeEvent;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.ascension.core.component.EcsComponentHolder;
import net.zic.ascension.api.ascension.core.component.EcsComponentInstance;
import net.zic.ascension.impl.datapack.component.RegistrationComponentType;
import net.zic.ascension.impl.core.component.RegistrationComponent;

/**
 * The system which handles properly ordering the registeries of blocks,
 * entities, and items
 */
@EventBusSubscriber(modid = AscensionCraft.MOD_ID)
public class BaseRegistrationSystem implements RegistrationSystem {

    @Override
    @SubscribeEvent
    public void onRegister(RegisteredEvent event) {
        EcsEntityInstance source = event.getSource().getEcsEntityInstance();
        EcsComponentHolder components = source.getComponentHolder();
        if (!components.hasComponent(RegistrationComponentType.IDENTIFIER)) {
            return;
        }

        EcsComponentInstance<?> component = components.getComponent(RegistrationComponentType.IDENTIFIER);

        component.asComponent(RegistrationComponent.class).getRegistrationOrder().forEach(id -> {
            SystemRegistry.safeAccess(SystemRegistry.REGISTRATION_SYSTEMS, id).onRegister(event);
        });
    }
}
