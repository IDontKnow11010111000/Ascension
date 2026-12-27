package net.zic.ascension.impl.core.component.technique;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.RegisterEcsComponent;
import net.zic.ascension.impl.core.component.*;

/**
 * The base componet type, which contains things all components share
 */
@RegisterEcsComponent
public class BaseTechniqueComponent
        extends BaseComponent {
    public BaseTechniqueComponent() {
    }

    @Override
    public MapCodec<BaseTechniqueComponent> codec() {
        return getCodec();
    }

    public static MapCodec<BaseTechniqueComponent> getCodec() {
        return RecordCodecBuilder
                .<BaseTechniqueComponent>mapCodec(
                        instance -> instance.point(new BaseTechniqueComponent()));
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "technique/base_technique_component");
    }
}
