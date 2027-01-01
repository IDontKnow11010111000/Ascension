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

@RegisterEcsComponent
public class BlockCollisionComponent extends BaseComponent {
    private final boolean noCollision;
    private final boolean noOcclusion;
    private final boolean forceSolid;
    private final boolean dynamicShape;

    public BlockCollisionComponent(
            boolean noCollision,
            boolean noOcclusion,
            boolean forceSolid,
            boolean dynamicShape) {
        this.noCollision = noCollision;
        this.noOcclusion = noOcclusion || noCollision;
        this.forceSolid = !noCollision && forceSolid;
        this.dynamicShape = dynamicShape;
    }

    public boolean hasNoCollision() {
        return noCollision;
    }

    public boolean hasNoOcclusion() {
        return noOcclusion;
    }

    public boolean isForceSolid() {
        return forceSolid;
    }

    public boolean hasDynamicShape() {
        return dynamicShape;
    }

    @Override
    public MapCodec<BlockCollisionComponent> codec() {
        return getCodec();
    }

    public static MapCodec<BlockCollisionComponent> getCodec() {
        return RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.BOOL.optionalFieldOf("no_collision", false).forGetter(BlockCollisionComponent::hasNoCollision),
                Codec.BOOL.optionalFieldOf("no_occlusion", false).forGetter(BlockCollisionComponent::hasNoOcclusion),
                Codec.BOOL.optionalFieldOf("force_solid", false).forGetter(BlockCollisionComponent::isForceSolid),
                Codec.BOOL.optionalFieldOf("dynamic_shape", false).forGetter(BlockCollisionComponent::hasDynamicShape))
                .apply(instance, BlockCollisionComponent::new));
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, BlockCollisionComponent> streamCodec() {
        return StreamCodec.composite(
                ByteBufCodecs.BOOL, BlockCollisionComponent::hasNoCollision,
                ByteBufCodecs.BOOL, BlockCollisionComponent::hasNoOcclusion,
                ByteBufCodecs.BOOL, BlockCollisionComponent::isForceSolid,
                ByteBufCodecs.BOOL, BlockCollisionComponent::hasDynamicShape,
                BlockCollisionComponent::new).cast();
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "block/collision");
    }
}
