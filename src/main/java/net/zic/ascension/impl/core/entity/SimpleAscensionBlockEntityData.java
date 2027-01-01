package net.zic.ascension.impl.core.entity;

import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.attachment.AttachmentSyncHandler;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentSerializer;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.rpg_engine.source.OriginSourcePatch;
import org.jetbrains.annotations.Nullable;

public class SimpleAscensionBlockEntityData {
    private final OriginSource source;
    private final BlockEntity blockEntity;

    public SimpleAscensionBlockEntityData(OriginSource source, BlockEntity blockEntity) {
        this.source = source;
        this.blockEntity = blockEntity;
        this.source.attachToBlockEntity(blockEntity);
    }

    public OriginSource getSource() {
        return source;
    }

    public BlockEntity getBlockEntity() {
        return blockEntity;
    }

    public static final class Provider implements IAttachmentSerializer<SimpleAscensionBlockEntityData> {
        @Override
        public SimpleAscensionBlockEntityData read(IAttachmentHolder holder, ValueInput input) {
            OriginSource source = new OriginSource();
            source.loadOriginSourceData(input);
            return holder instanceof BlockEntity be
                    ? new SimpleAscensionBlockEntityData(source, be)
                    : null;
        }

        @Override
        public boolean write(SimpleAscensionBlockEntityData attachment, ValueOutput output) {
            attachment.getSource().writeOriginSourceData(output);
            return true;
        }
    }

    public static final class SyncHandler implements AttachmentSyncHandler<SimpleAscensionBlockEntityData> {
        @Override
        public void write(RegistryFriendlyByteBuf buf, SimpleAscensionBlockEntityData attachment, boolean initialSync) {
            OriginSourcePatch patch = initialSync
                    ? attachment.getSource().resolveFullPatch()
                    : attachment.getSource().resolvePatch();
            OriginSourcePatch.encodePatch(patch, buf, buf.registryAccess());
        }

        @Override
        public @Nullable SimpleAscensionBlockEntityData read(
                IAttachmentHolder holder,
                RegistryFriendlyByteBuf buf,
                @Nullable SimpleAscensionBlockEntityData previousValue) {
            if (!(holder instanceof BlockEntity be)) {
                return previousValue;
            }
            SimpleAscensionBlockEntityData data = previousValue != null
                    ? previousValue
                    : new SimpleAscensionBlockEntityData(new OriginSource(), be);
            data.getSource().applyPatch(buf);
            return data;
        }
    }
}
