package net.zic.ascension.impl.core.component;

import net.minecraft.core.RegistryAccess;
import com.google.gson.JsonElement;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.zic.ascension.api.ascension.core.component.EcsComponentData;
import net.zic.ascension.api.ascension.core.component.EcsComponent;
import net.zic.ascension.api.rpg_engine.source.data_source.util.SerializerHandler;
import net.zic.ascension.api.rpg_engine.source.data_source.util.SyncHandler;
import net.minecraft.resources.Identifier;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.RegisterEcsComponent;

/**
 * The base componet type, which contains things all components share
 */
@RegisterEcsComponent
public class BaseComponent
        implements EcsComponent<BaseComponent.Data> {

    private static final SerializerHandler<Data> SERIALIZER_HANDLER = new DataSerializerHandler();
    private static final SyncHandler<Data> SYNC_HANDLER = new SyncHandler.UnitSyncHandler<>();

    @Override
    public Data newData(RegistryAccess access) {
        return new Data();
    }

    @Override
    public SerializerHandler<Data> serializerHandler() {
        return SERIALIZER_HANDLER;
    }

    @Override
    public SyncHandler<Data> syncHandler() {
        return SYNC_HANDLER;
    }

    // ──Data────────────────────────────────────────────────────────

    // base components hold no state
    public static final class Data implements EcsComponentData {
    }

    private static final class DataSerializerHandler implements SerializerHandler<Data> {
        @Override
        public Data read(ValueInput input, RegistryAccess access) {
            return new Data();
        }

        @Override
        public void write(Data writable, ValueOutput output, RegistryAccess access) {
        }
    }

    @Override
    public MapCodec<? extends EcsComponent<Data>> codec() {
        return getCodec();
    }

    public static MapCodec<? extends EcsComponent<Data>> getCodec() {
        return RecordCodecBuilder
                .<BaseComponent>mapCodec(
                        instance -> instance.point(new BaseComponent()));
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "base_component");
    }
}
