package net.zic.ascension.common.data_components;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.ascension.core.source.AscensionOriginSourceHelper;

public record OriginSourceItemData(CompoundTag data) {

    public static final DeferredRegister.DataComponents DATA_COMPONENTS = DeferredRegister
            .createDataComponents(Registries.DATA_COMPONENT_TYPE, AscensionCraft.MOD_ID);

    public static final OriginSourceItemData EMPTY = new OriginSourceItemData(new CompoundTag());

    public static final Codec<OriginSourceItemData> CODEC = CompoundTag.CODEC
            .xmap(OriginSourceItemData::new, OriginSourceItemData::data);

    public static final StreamCodec<ByteBuf, OriginSourceItemData> STREAM_CODEC = ByteBufCodecs.COMPOUND_TAG
            .map(OriginSourceItemData::new, OriginSourceItemData::data);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<OriginSourceItemData>> TYPE = DATA_COMPONENTS
            .registerComponentType(
                    "origin_source_data",
                    builder -> builder
                            .persistent(CODEC)
                            .networkSynchronized(STREAM_CODEC));

    public static void register(IEventBus bus) {
        DATA_COMPONENTS.register(bus);
    }

    public OriginSourceItemData {
        data = data == null ? new CompoundTag() : data.copy();
    }

    public boolean isEmpty() {
        return data.isEmpty();
    }

    public static OriginSourceItemData fromOriginSource(OriginSource source, HolderLookup.Provider registries) {
        if (source == null) {
            return EMPTY;
        }
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        source.writeOriginSourceData(output);
        CompoundTag tag = output.buildResult();
        return tag.isEmpty() ? EMPTY : new OriginSourceItemData(tag);
    }

    public void applyTo(OriginSource target, HolderLookup.Provider registries) {
        if (target == null || data.isEmpty()) {
            return;
        }
        AscensionOriginSourceHelper.ensureEcsDataSource(target);
        ValueInput input = TagValueInput.create(ProblemReporter.DISCARDING, registries, data);
        target.loadOriginSourceData(input);
    }

    public OriginSource toOriginSource(HolderLookup.Provider registries) {
        OriginSource source = new OriginSource();
        applyTo(source, registries);
        return source;
    }

    @Override
    public CompoundTag data() {
        return data.copy();
    }
}
