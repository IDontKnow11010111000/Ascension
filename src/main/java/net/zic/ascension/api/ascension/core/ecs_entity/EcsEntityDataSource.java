package net.zic.ascension.api.ascension.core.ecs_entity;

import net.minecraft.core.RegistryAccess;
import net.minecraft.world.entity.LivingEntity;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.rpg_engine.source.data_source.DataSource;
import net.zic.ascension.api.rpg_engine.source.data_source.LoadPriority;
import net.zic.ascension.api.rpg_engine.source.data_source.util.SerializerHandler;
import net.zic.ascension.api.rpg_engine.source.data_source.util.SyncHandler;

public class EcsEntityDataSource implements DataSource<EcsEntityHolder> {
    public static final SerializerHandler<EcsEntityHolder> SERIALIZER_HANDLER = new EcsEntitySerializerHandler();
    public static final SyncHandler<EcsEntityHolder> FULL_PATCH_SYNC_HANDLER = new EcsEntitySyncHandlers.FullPatchSyncHandler();
    public static final SyncHandler<EcsEntityHolder> PARTIAL_PATCH_SYNC_HANDLER = new EcsEntitySyncHandlers.PartialPatchSyncHandler();

    @Override
    public LoadPriority loadPriority() {
        return LoadPriority.HIGH;
    }

    @Override
    public void onAdded(OriginSource source, EcsEntityHolder holder) {
        for (EcsEntityInstance instance : holder.getEcsEntities()) {
            instance.onAdded(source);
        }
    }

    @Override
    public void onRemoved(OriginSource source, EcsEntityHolder holder) {
        for (EcsEntityInstance instance : holder.getEcsEntities()) {
            instance.onRemoved(source);
        }
    }

    @Override
    public void preFinishedLoading(OriginSource source, EcsEntityHolder holder) {
    }

    @Override
    public void finishedLoading(OriginSource source, EcsEntityHolder holder) {
    }

    @Override
    public void applyToEntity(LivingEntity entity, EcsEntityHolder holder) {
        for (EcsEntityInstance instance : holder.loadedOrder) {
            instance.applyToEntity(entity);
        }
    }

    @Override
    public void removeFromEntity(LivingEntity entity, EcsEntityHolder holder) {
        for (EcsEntityInstance instance : holder.loadedOrder.reversed()) {
            instance.removeFromEntity(entity);
        }
    }

    @Override
    public EcsEntityHolder newInstance(RegistryAccess access) {
        return new EcsEntityHolder();
    }

    @Override
    public Class<EcsEntityHolder> getInstanceClass() {
        return EcsEntityHolder.class;
    }

    @Override
    public SerializerHandler<EcsEntityHolder> serializerHandler() {
        return SERIALIZER_HANDLER;
    }

    @Override
    public SyncHandler<EcsEntityHolder> syncHandler(boolean fullPatch) {
        return fullPatch ? FULL_PATCH_SYNC_HANDLER : PARTIAL_PATCH_SYNC_HANDLER;
    }
}
