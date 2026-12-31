package net.zic.ascension.impl.core.system.legacy;

import net.zic.ascension.api.ascension.core.CoreDataSources;
import net.zic.ascension.api.ascension.core.component.EcsComponentInstance;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntityInstance;
import net.zic.ascension.api.ascension.core.source.AscensionOriginSourceHelper;
import net.zic.ascension.api.ascension.core.system.OnAddedSystem;
import net.zic.ascension.api.ascension.core.system.PredicateSystem;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.impl.core.component.legacy.AddSkillsComponent;

/**
 * Handles granting and revoking legacy skills for {@link AddSkillsComponent}
 * across entity lifecycle hooks ({@link OnAddedSystem}) and predicate rechecks
 * ({@link PredicateSystem}).
 */
public final class AddSkillsSystem implements PredicateSystem, OnAddedSystem {

    public static final AddSkillsSystem INSTANCE = new AddSkillsSystem();

    private AddSkillsSystem() {
    }

    @Override
    public void onAdded(OriginSource source, EcsEntityInstance instance) {
        check(source, instance);
    }

    @Override
    public void onRemoved(OriginSource source, EcsEntityInstance instance) {
        if (source == null || instance == null) {
            return;
        }

        EcsComponentInstance<?> compInst = instance.getComponentHolder()
                .getComponent(AddSkillsComponent.getIdentifier());
        if (compInst == null
                || !(compInst.getComponent() instanceof AddSkillsComponent addSkills)
                || !(compInst.getData() instanceof AddSkillsComponent.Data skillData)) {
            return;
        }

        source.startProcess("add_skills_revoke");
        try {
            addSkills.revokeAll(source, instance.getEcsEntityId(), skillData);
        } finally {
            AscensionOriginSourceHelper.resolveProcess(source, "add_skills_revoke");
        }
    }

    @Override
    public void check(OriginSource source, EcsEntityInstance instance) {
        if (source == null || instance == null) {
            return;
        }

        EcsComponentInstance<?> compInst = instance.getComponentHolder()
                .getComponent(AddSkillsComponent.getIdentifier());
        if (compInst == null
                || !(compInst.getComponent() instanceof AddSkillsComponent addSkills)
                || !(compInst.getData() instanceof AddSkillsComponent.Data skillData)) {
            return;
        }

        source.startProcess("add_skills_sync");
        try {
            if (addSkills.syncSkills(source, instance, skillData)) {
                instance.getComponentHolder().markComponentDirty(AddSkillsComponent.getIdentifier());
                var holder = source.getDataSource(CoreDataSources.ECS_ENTITY_DATA_SOURCE.get());
                if (holder != null && holder.hasEcsEntity(instance.getEcsEntityId())) {
                    holder.markEcsEntityDirty(instance.getEcsEntityId());
                    source.markDataSourceDirty(CoreDataSources.ECS_ENTITY_DATA_SOURCE.getId());
                }
            }
        } finally {
            AscensionOriginSourceHelper.resolveProcess(source, "add_skills_sync");
        }
    }
}
