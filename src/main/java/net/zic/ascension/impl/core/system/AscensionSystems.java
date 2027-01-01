package net.zic.ascension.impl.core.system;

import net.zic.ascension.api.ascension.core.RegisterEcsSystem;
import net.zic.ascension.api.ascension.core.system.PredicateSystem;
import net.minecraft.resources.Identifier;
import net.zic.ascension.api.ascension.core.SystemRegistry;
import net.zic.ascension.impl.core.system.item.*;
import net.zic.ascension.impl.core.system.legacy.*;
import net.zic.ascension.impl.core.system.on_added.*;
import net.zic.ascension.AscensionCraft;

// TODO: migrate eveything over to final classes + INSTANCE constant
@RegisterEcsSystem
public final class AscensionSystems {
    public AscensionSystems() {
        new OnAddedSystems();
        new PredicateSystems();
        new ItemSystems();
        new ModelSystems();
        new RegistrationSystems();
    }

    public static Identifier REQUIREMENT_SYSTEM = AscensionCraft.prefix("on_added/requirement");
    public static Identifier ADDED_SKILL_SYSTEM = AscensionCraft.prefix("on_added/added_skill");
    public static Identifier EVOLUTION_SYSTEM = AscensionCraft.prefix("on_added/evolution");
    public static Identifier STAT_GROWTH_SYSTEM = AscensionCraft.prefix("on_added/stat_growth");

    public final class PredicateSystems {
        public PredicateSystems() {
            // This one *must* come first, so when we make this a system registry it should
            // be a LinkedHashMap
            PredicateSystem.PREDICATE_SYSTEMS.add(RequirementSystem.INSTANCE);
            PredicateSystem.PREDICATE_SYSTEMS.add(new AddEcsEntitiesSystem());
            PredicateSystem.PREDICATE_SYSTEMS.add(AddSkillsSystem.INSTANCE);
            PredicateSystem.PREDICATE_SYSTEMS.add(StatSystem.INSTANCE);
            PredicateSystem.PREDICATE_SYSTEMS.add(EcsEntityEvolutionSystem.INSTANCE);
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

    public static final class BlockSystems {
        public static final BaseBlockSystem BASE_BLOCK_SYSTEM = new BaseBlockSystem();
    }

    public static final class BlockEntitySystems {
        public static final BaseBlockEntitySystem BASE_BLOCK_ENTITY_SYSTEM = new BaseBlockEntitySystem();
    }

    public final class OnAddedSystems {
        public static Identifier DEBUG_ON_ADDED_SYSTEM = AscensionCraft.prefix("on_added/debug");
        public static Identifier EVOLUTION_SYSTEM = AscensionCraft.prefix("on_added/evolution");
        public static Identifier STAT_SYSTEM = AscensionCraft.prefix("on_added/stat_growth");

        public static BaseOnAddedSystem BASE_ON_ADDED_SYSTEM = new BaseOnAddedSystem();

        public OnAddedSystems() {
            SystemRegistry.register(SystemRegistry.ON_ADDED_SYSTEMS, DEBUG_ON_ADDED_SYSTEM,
                    DebugLogOnAddedSystem.INSTANCE);
            SystemRegistry.register(SystemRegistry.ON_ADDED_SYSTEMS, REQUIREMENT_SYSTEM,
                    RequirementSystem.INSTANCE);
            SystemRegistry.register(SystemRegistry.ON_ADDED_SYSTEMS, ADDED_SKILL_SYSTEM, AddSkillsSystem.INSTANCE);
            SystemRegistry.register(SystemRegistry.ON_ADDED_SYSTEMS, STAT_SYSTEM, StatSystem.INSTANCE);
            SystemRegistry.register(SystemRegistry.ON_ADDED_SYSTEMS, EVOLUTION_SYSTEM,
                    EcsEntityEvolutionSystem.INSTANCE);
        }
    }

    public final class ModelSystems {

        public ModelSystems() {
        }
    }

    public final class RegistrationSystems {
        public static Identifier BASE_ITEM_SYSTEM = Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID,
                "item_system");
        public static Identifier BASE_BLOCK_SYSTEM = Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID,
                "block_system");

        public RegistrationSystems() {
            SystemRegistry.register(SystemRegistry.REGISTRATION_SYSTEMS, BASE_ITEM_SYSTEM,
                    ItemSystems.BASE_ITEM_SYSTEM);
            SystemRegistry.register(SystemRegistry.REGISTRATION_SYSTEMS, BASE_BLOCK_SYSTEM,
                    BlockSystems.BASE_BLOCK_SYSTEM);
        }
    }
}
