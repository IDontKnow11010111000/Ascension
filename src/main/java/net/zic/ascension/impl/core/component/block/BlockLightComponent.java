package net.zic.ascension.impl.core.component.block;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.RegisterEcsComponent;
import net.zic.ascension.impl.core.component.BaseComponent;

import java.util.Optional;

@RegisterEcsComponent
public class BlockLightComponent extends BaseComponent {
    private final int lightLevel;
    private final Optional<String> stateProperty;

    public BlockLightComponent(int lightLevel, Optional<String> stateProperty) {
        this.lightLevel = Math.clamp(lightLevel, 0, 15);
        this.stateProperty = stateProperty;
    }

    public int getLightLevel() {
        return lightLevel;
    }

    public Optional<String> getStateProperty() {
        return stateProperty;
    }

    @Override
    public MapCodec<BlockLightComponent> codec() {
        return getCodec();
    }

    public static MapCodec<BlockLightComponent> getCodec() {
        return RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.INT.fieldOf("light_level").forGetter(BlockLightComponent::getLightLevel),
                Codec.STRING.optionalFieldOf("property").forGetter(BlockLightComponent::getStateProperty))
                .apply(instance, BlockLightComponent::new));
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, BlockLightComponent> streamCodec() {
        return StreamCodec.composite(
                ByteBufCodecs.INT, BlockLightComponent::getLightLevel,
                ByteBufCodecs.optional(ByteBufCodecs.STRING_UTF8), BlockLightComponent::getStateProperty,
                BlockLightComponent::new).cast();
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "block/light");
    }
}
