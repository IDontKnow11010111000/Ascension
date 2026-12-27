package net.zic.ascension.impl.core.system.on_added;

import net.zic.ascension.api.ascension.core.system.OnAddedSystem;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.zenithlib.stats.Stat;
import net.zic.zenithlib.stats.ZenithStatHelper;
import net.zic.zenithlib.value_containers.typed.Modifier;
import net.zic.zenithlib.value_containers.typed.ModifierHolder;
import net.zic.zenithlib.value_containers.typed.ValueContainer;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.impl.core.component.on_added.PassiveStatComponent;
import net.zic.ascension.AscensionCraft;

import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import java.util.Optional;

/**
 * Systems which do things when an EcsEntity is added to an origin source
 */
public class PassiveStatSystem implements OnAddedSystem {
    @Override
    public void onAdded(OriginSource source, EcsEntityInstance instance) {
        Optional<PassiveStatComponent> component = instance.getEcsEntity().getComponent(PassiveStatComponent.class);

        if (component.isPresent()) {
            component.get().getStats().reversed()
                    .forEach(modifier -> {
                        Stat stat = ZenithStatHelper.stat(modifier.getStat());

                        if (modifier.getFlat()) {
                            source.addFlatStatModifier(stat, modifier.buildModifier());
                        } else {
                            source.addMultiplierStatModifier(stat, modifier.buildModifier());
                        }
                    });
            source.updateEntityStatHolder();

        }

    }

    @Override
    public void onRemoved(OriginSource source, EcsEntityInstance instance) {
        Optional<PassiveStatComponent> component = instance.getEcsEntity().getComponent(PassiveStatComponent.class);

        if (component.isPresent()) {
            component.get().getStats()
                    .forEach(modifier -> {
                        Stat stat = ZenithStatHelper.stat(modifier.getStat());
                        source.removeStatModifier(stat, modifier.getId());
                    });
            source.updateEntityStatHolder();
        }
    }
}
