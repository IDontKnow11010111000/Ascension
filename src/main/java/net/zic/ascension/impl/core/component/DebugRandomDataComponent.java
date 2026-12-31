package net.zic.ascension.impl.core.component;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.RegisterEcsComponent;
import net.zic.ascension.api.ascension.core.component.EcsComponent;
import net.zic.ascension.api.ascension.core.component.EcsComponentData;
import net.zic.ascension.api.rpg_engine.source.data_source.util.SerializerHandler;
import net.zic.ascension.api.rpg_engine.source.data_source.util.SyncHandler;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Debug component that generates a random integer on
 * {@link #newData(RegistryAccess)}
 * and persists it across disk save/load and network sync.
 */
@RegisterEcsComponent
public class DebugRandomDataComponent implements EcsComponent<DebugRandomDataComponent.Data> {

    private static final SerializerHandler<Data> SERIALIZER_HANDLER = new DataSerializerHandler();
    private static final SyncHandler<Data> SYNC_HANDLER = new DataSyncHandler();

    @Override
    public Data newData(RegistryAccess access) {
        return new Data(ThreadLocalRandom.current().nextInt());
    }

    @Override
    public SerializerHandler<Data> serializerHandler() {
        return SERIALIZER_HANDLER;
    }

    @Override
    public SyncHandler<Data> syncHandler() {
        return SYNC_HANDLER;
    }

    // ──Data────────────────────────────────────────────────────────────────────

    public static final class Data implements EcsComponentData {
        private int value;

        public Data(int value) {
            this.value = value;
        }

        public int getValue() {
            return value;
        }

        public void setValue(int value) {
            this.value = value;
        }
    }

    private static final class DataSerializerHandler implements SerializerHandler<Data> {
        private static final String KEY_VALUE = "value";

        @Override
        public Data read(ValueInput input, RegistryAccess access) {
            int saved = input.getIntOr(KEY_VALUE, ThreadLocalRandom.current().nextInt());
            return new Data(saved);
        }

        @Override
        public void write(Data writable, ValueOutput output, RegistryAccess access) {
            output.putInt(KEY_VALUE, writable.getValue());
        }
    }

    private static final class DataSyncHandler implements SyncHandler<Data> {
        @Override
        public void encode(Data encodable, ByteBuf buf, RegistryAccess access) {
            buf.writeInt(encodable.getValue());
        }

        @Override
        public void decode(Data existingEncodable, ByteBuf buf, RegistryAccess access) {
            existingEncodable.setValue(buf.readInt());
        }
    }

    // ──Codec & Identifier──────────────────────────────────────────────────────

    @Override
    public MapCodec<? extends EcsComponent<Data>> codec() {
        return getCodec();
    }

    public static MapCodec<DebugRandomDataComponent> getCodec() {
        return RecordCodecBuilder.mapCodec(instance -> instance.point(new DebugRandomDataComponent()));
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "debug_random_data");
    }
}
