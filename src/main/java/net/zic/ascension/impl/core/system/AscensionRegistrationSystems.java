package net.zic.ascension.impl.core.system;

import net.minecraft.resources.Identifier;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.SystemRegistry;
import net.zic.ascension.api.ascension.core.RegisterEcsSystem;

@RegisterEcsSystem
public final class AscensionRegistrationSystems {
    public static Identifier BASE_ITEM_SYSTEM = Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID,
            "item_system");

    public AscensionRegistrationSystems() {
        SystemRegistry.register(SystemRegistry.REGISTRATION_SYSTEMS, BASE_ITEM_SYSTEM, new BaseItemSystem());
    }
}
