package net.zic.ascension.impl.datapack.component.cultivation;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.Codec;
import net.zic.ascension.AscensionCraft;
import net.minecraft.resources.Identifier;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.zic.ascension.api.ascension.datapack.component.EcsComponentType;
import net.zic.ascension.impl.core.component.cultivation.CultivationLimitComponent;

public class CultivationLimitComponentType extends EcsComponentType {
    @Override
    public Identifier asIdentifier() {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "cultivation_limit_component");
    }

    @Override
    public MapCodec<CultivationLimitComponent> codec() {
        return RecordCodecBuilder
                .<CultivationLimitComponent>mapCodec(
                        instance -> instance.group(
                                Codec.INT.optionalFieldOf("maxMajorRealm")
                                        .forGetter(component -> component.getMaxMajorRealm()),
                                Codec.INT.optionalFieldOf("maxMinorRealm")
                                        .forGetter(component -> component.getMaxMajorRealm()))
                                .apply(instance, CultivationLimitComponent::new));
    }
}
