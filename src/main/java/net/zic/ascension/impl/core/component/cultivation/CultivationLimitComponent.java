package net.zic.ascension.impl.core.component.cultivation;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.zic.ascension.impl.core.component.BaseComponent;
import net.zic.ascension.api.ascension.core.RegisterEcsComponent;
import net.minecraft.resources.Identifier;
import net.zic.ascension.AscensionCraft;

import java.util.Optional;

/**
 * Optional limits on cultivation for an EcsEntity
 */
@RegisterEcsComponent
public class CultivationLimitComponent
        extends BaseComponent {
    private final Optional<Integer> maxMajorRealm;
    private final Optional<Integer> maxMinorRealm;

    public CultivationLimitComponent(Optional<Integer> maxMajorRealm, Optional<Integer> maxMinorRealm) {
        this.maxMajorRealm = maxMajorRealm;
        this.maxMinorRealm = maxMinorRealm;
    }

    public Optional<Integer> getMaxMajorRealm() {
        return maxMajorRealm;
    }

    public Optional<Integer> getMaxMinorRealm() {
        return maxMinorRealm;
    }

    @Override
    public MapCodec<CultivationLimitComponent> codec() {
        return getCodec();
    }

    public static MapCodec<CultivationLimitComponent> getCodec() {
        return RecordCodecBuilder
                .<CultivationLimitComponent>mapCodec(
                        instance -> instance.group(
                                Codec.INT.optionalFieldOf("maxMajorRealm")
                                        .forGetter(component -> component.getMaxMajorRealm()),
                                Codec.INT.optionalFieldOf("maxMinorRealm")
                                        .forGetter(component -> component.getMaxMajorRealm()))
                                .apply(instance, CultivationLimitComponent::new));
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "cultivation_limit_component");
    }
}
