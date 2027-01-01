package net.zic.ascension.impl.core.system.on_added;

import net.minecraft.resources.Identifier;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.CoreDataSources;
import net.zic.ascension.api.ascension.core.RegisterEcsSystem;
import net.zic.ascension.api.ascension.core.component.EcsComponentInstance;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityHolder;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.ascension.core.source.AscensionOriginSourceHelper;
import net.zic.ascension.api.ascension.core.system.OnAddedSystem;
import net.zic.ascension.api.ascension.core.system.PredicateSystem;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.impl.core.component.on_added.StatComponent;
import net.zic.ascension.impl.core.component.on_added.StatEntry;
import net.zic.ascension.impl.core.component.on_added.StatGrowthComponent;
import net.zic.zenithlib.stats.Stat;
import net.zic.zenithlib.stats.ZenithStatHelper;

import java.util.List;
import java.util.Optional;

@RegisterEcsSystem
public class StatSystem implements OnAddedSystem, PredicateSystem {
    public static final StatSystem INSTANCE = new StatSystem();

    @Override
    public void onAdded(OriginSource source, EcsEntityInstance instance) {
        if (source == null || instance == null) {
            return;
        }

        // 1. Apply static StatComponent modifiers if present
        Optional<StatComponent> statComp = instance.getEcsEntity().getComponent(StatComponent.class,
                AscensionCraft.prefix("stat"));
        if (statComp.isPresent()) {
            Identifier ownerId = instance.getEcsEntityId();
            List<StatEntry> entries = statComp.get().getStats();
            for (int i = entries.size() - 1; i >= 0; i--) {
                StatEntry entry = entries.get(i);
                Stat stat = ZenithStatHelper.stat(entry.getStat());
                if (stat == null) {
                    continue;
                }
                if (entry.getFlat()) {
                    source.addFlatStatModifier(stat, entry.buildModifier(ownerId));
                } else {
                    source.addMultiplierStatModifier(stat, entry.buildModifier(ownerId));
                }
            }
            source.updateEntityStatHolder();
        }

        // 2. Apply dynamic StatGrowthComponent modifiers if present
        EcsComponentInstance<?> growthCompInst = instance.getComponentHolder()
                .getComponent(StatGrowthComponent.getIdentifier());
        if (growthCompInst != null
                && growthCompInst.getComponent() instanceof StatGrowthComponent statGrowth
                && growthCompInst.getData() instanceof StatGrowthComponent.Data growthData) {
            if (statGrowth.syncStats(source, instance, growthData)) {
                instance.getComponentHolder().markComponentDirty(StatGrowthComponent.getIdentifier());
            }
        }
    }

    @Override
    public void onRemoved(OriginSource source, EcsEntityInstance instance) {
        if (source == null || instance == null) {
            return;
        }

        // 1. Remove static StatComponent modifiers if present
        Optional<StatComponent> statComp = instance.getEcsEntity().getComponent(StatComponent.class,
                AscensionCraft.prefix("stat"));
        if (statComp.isPresent()) {
            Identifier ownerId = instance.getEcsEntityId();
            for (StatEntry entry : statComp.get().getStats()) {
                entry.remove(source, ownerId);
            }
            source.updateEntityStatHolder();
        }

        // 2. Remove dynamic StatGrowthComponent modifiers if present
        EcsComponentInstance<?> growthCompInst = instance.getComponentHolder()
                .getComponent(StatGrowthComponent.getIdentifier());
        if (growthCompInst != null
                && growthCompInst.getComponent() instanceof StatGrowthComponent statGrowth
                && growthCompInst.getData() instanceof StatGrowthComponent.Data growthData) {
            statGrowth.removeStats(source, instance, growthData);
        }
    }

    @Override
    public void check(OriginSource source, EcsEntityInstance instance) {
        if (source == null || instance == null) {
            return;
        }

        // Never re-apply growth modifiers while an entity is suspended or removed
        EcsEntityHolder holder = source.getDataSource(CoreDataSources.ECS_ENTITY_DATA_SOURCE.get());
        if (holder == null || !holder.hasEcsEntity(instance.getEcsEntityId())) {
            return;
        }

        EcsComponentInstance<?> growthCompInst = instance.getComponentHolder()
                .getComponent(StatGrowthComponent.getIdentifier());
        if (growthCompInst != null
                && growthCompInst.getComponent() instanceof StatGrowthComponent statGrowth
                && growthCompInst.getData() instanceof StatGrowthComponent.Data growthData) {
            if (statGrowth.syncStats(source, instance, growthData)) {
                instance.getComponentHolder().markComponentDirty(StatGrowthComponent.getIdentifier());
                AscensionOriginSourceHelper.markEcsEntityDirty(source, instance.getEcsEntityId());
            }
        }
    }
}
