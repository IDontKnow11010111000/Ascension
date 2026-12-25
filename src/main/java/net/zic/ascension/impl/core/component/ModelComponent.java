package net.zic.ascension.impl.core.component;

import net.minecraft.resources.Identifier;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.RegisterEcsComponent;

@RegisterEcsComponent
public class ModelComponent extends BaseComponent {

    public boolean isItem() {
        // TODO: not this
        return true;
    }

    public class FlatItemModel {
    }

    @Override
    public Identifier identifier() {
        return getIdentifier();
    }

    public static Identifier getIdentifier() {
        return Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID, "base_model_component");
    }
}
