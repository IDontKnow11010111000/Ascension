package net.zic.ascension.impl.core.component;

import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.mojang.serialization.MapCodec;
import net.minecraft.resources.Identifier;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.RegisterEcsComponent;
import net.zic.ascension.api.ascension.core.component.EcsComponent;
import net.zic.ascension.api.rpg_engine.source.data_source.util.SyncHandler;

@RegisterEcsComponent
public class ModelComponent extends BaseComponent {
    public boolean isItem() {
        // TODO: not this
        return true;
    }

    public class FlatItemModel {
    }

    @Override
    public MapCodec<? extends EcsComponent<Data>> codec() {
        return getCodec();
    }

    public static MapCodec<? extends EcsComponent<Data>> getCodec() {
        return RecordCodecBuilder
                .<BaseComponent>mapCodec(
                        instance -> instance.point(new ModelComponent()));
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "base_model_component");
    }
}
