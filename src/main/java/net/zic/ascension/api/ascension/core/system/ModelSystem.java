package net.zic.ascension.api.ascension.core.system;

import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;

/**
 * Systems which generate (or reference) models
 */
public interface ModelSystem extends EcsSystem {
    abstract void registerModels(BlockModelGenerators blockModels, ItemModelGenerators itemModels);
}
