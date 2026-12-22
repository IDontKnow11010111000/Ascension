package net.zic.ascension.impl.datapack.component;

import com.mojang.serialization.MapCodec;
import net.zic.ascension.AscensionCraft;
import net.minecraft.resources.Identifier;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.zic.ascension.api.ascension.datapack.component.EcsComponentType;
import net.zic.ascension.impl.core.component.BaseComponent;

public class BaseComponentType extends EcsComponentType {
    @Override
    public Identifier asIdentifier() {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "base_component");
    }

    @Override
    public MapCodec<BaseComponent> codec() {
        return RecordCodecBuilder
                .<BaseComponent>mapCodec(
                        instance -> instance.point(new BaseComponent()));
    }
}
