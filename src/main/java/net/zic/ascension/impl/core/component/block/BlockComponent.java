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
public class BlockComponent extends BaseComponent {
    private final String blockName;
    private final boolean hasItem;

    public BlockComponent(String blockName, boolean hasItem) {
        this.blockName = blockName;
        this.hasItem = hasItem;
    }

    public String getBlockName() {
        return blockName;
    }

    public boolean hasItem() {
        return hasItem;
    }

    public String resolveBlockName(Identifier entityId) {
        if (blockName != null && !blockName.isBlank()) {
            return blockName;
        }
        String path = entityId.getPath();
        int slash = path.lastIndexOf('/');
        return slash >= 0 ? path.substring(slash + 1) : path;
    }

    @Override
    public MapCodec<BlockComponent> codec() {
        return getCodec();
    }

    public static MapCodec<BlockComponent> getCodec() {
        return RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.STRING.fieldOf("block_name").forGetter(BlockComponent::getBlockName),
                Codec.BOOL.optionalFieldOf("has_item", true).forGetter(BlockComponent::hasItem))
                .apply(instance, BlockComponent::new));
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, BlockComponent> streamCodec() {
        return StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, BlockComponent::getBlockName,
                ByteBufCodecs.BOOL, BlockComponent::hasItem,
                BlockComponent::new).cast();
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "block/block");
    }
}
