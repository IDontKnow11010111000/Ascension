package net.zic.ascension.impl.core.system;

import net.zic.ascension.api.ascension.core.RegisterEcsSystem;
import net.zic.ascension.api.ascension.core.system.PredicateSystem;
import net.minecraft.resources.Identifier;
import net.zic.ascension.api.ascension.core.SystemRegistry;
import net.zic.ascension.impl.core.system.item.*;
import net.zic.ascension.impl.core.system.on_added.*;
import net.zic.ascension.AscensionCraft;

@RegisterEcsSystem
public final class AscensionSystems {
    public AscensionSystems() {
        new ItemSystems();
        new ModelSystems();
        new RegistrationSystems();
        new OnAddedSystems();
        new PredicateSystems();
    }

    public final class PredicateSystems {
        public PredicateSystems() {
            // TODO: make into a SystemRegistry
            PredicateSystem.PREDICATE_SYSTEMS.add(new AddEcsEntitiesSystem());
            PredicateSystem.PREDICATE_SYSTEMS.add(new EcsEntityEvolutionSystem());
        }
    }

    public class ItemSystems {
        // TODO: add item systems (once their implemented)

        public static Identifier FOOD_SYSTEM = Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID,
                "item/food_system");
        public static Identifier SINGLE_USE_SYSTEM = Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID,
                "item/single_use_system");
        public static Identifier TRANSFER_SYSTEM = Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID,
                "item/transfer_system");

        public static BaseItemSystem BASE_ITEM_SYSTEM = new BaseItemSystem();

        public ItemSystems() {
            SystemRegistry
                    .register(SystemRegistry.ITEM_SYSTEMS, TRANSFER_SYSTEM, new TransferSystem());
            SystemRegistry
                    .register(SystemRegistry.ITEM_SYSTEMS, FOOD_SYSTEM, new FoodSystem());
            SystemRegistry
                    .register(SystemRegistry.ITEM_SYSTEMS, SINGLE_USE_SYSTEM, new SingleUseSystem());
            SystemRegistry
                    .register(SystemRegistry.ITEM_SYSTEMS, TRANSFER_SYSTEM, new TransferSystem());
        }
    }

    public final class OnAddedSystems {
        public static Identifier PASSIVE_STAT_SYSTEM = AscensionCraft.prefix("on_added/passive_stat_system");
        public static Identifier DEBUG_ON_ADDED_SYSTEM = AscensionCraft.prefix("on_added/debug");

        public static BaseOnAddedSystem BASE_ON_ADDED_SYSTEM = new BaseOnAddedSystem();

        public OnAddedSystems() {
            SystemRegistry.register(SystemRegistry.ON_ADDED_SYSTEMS, PASSIVE_STAT_SYSTEM, new PassiveStatSystem());
            SystemRegistry.register(SystemRegistry.ON_ADDED_SYSTEMS, DEBUG_ON_ADDED_SYSTEM,
                    new DebugLogOnAddedSystem());
        }
    }

    public final class ModelSystems {

        public ModelSystems() {
        }
    }

    public final class RegistrationSystems {
        public static Identifier BASE_ITEM_SYSTEM = Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID,
                "item_system");

        public RegistrationSystems() {
            SystemRegistry.register(SystemRegistry.REGISTRATION_SYSTEMS, BASE_ITEM_SYSTEM,
                    ItemSystems.BASE_ITEM_SYSTEM);
        }
    }
}
