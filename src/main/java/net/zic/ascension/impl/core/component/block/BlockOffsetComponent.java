package net.zic.ascension.impl.core.component.block;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.RegisterEcsComponent;
import net.zic.ascension.impl.core.component.BaseComponent;

import java.util.Locale;

@RegisterEcsComponent
public class BlockOffsetComponent extends BaseComponent {
    private final String offsetType;

    public BlockOffsetComponent(String offsetType) {
        this.offsetType = offsetType.trim().toLowerCase(Locale.ROOT);
    }

    public String getOffsetType() {
        return offsetType;
    }

    public BlockBehaviour.OffsetType toVanillaOffsetType() {
        return switch (offsetType) {
            case "xz" -> BlockBehaviour.OffsetType.XZ;
            case "xyz" -> BlockBehaviour.OffsetType.XYZ;
            default -> BlockBehaviour.OffsetType.NONE;
        };
    }

    @Override
    public MapCodec<BlockOffsetComponent> codec() {
        return getCodec();
    }

    public static MapCodec<BlockOffsetComponent> getCodec() {
        return RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.STRING.fieldOf("offset_type").forGetter(BlockOffsetComponent::getOffsetType))
                .apply(instance, BlockOffsetComponent::new));
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, BlockOffsetComponent> streamCodec() {
        return StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, BlockOffsetComponent::getOffsetType,
                BlockOffsetComponent::new).cast();
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "block/offset");
    }
}
