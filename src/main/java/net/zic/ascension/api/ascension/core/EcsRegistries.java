package net.zic.ascension.api.ascension.core;

import com.google.gson.JsonElement;
import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.language.ModFileScanData;
import org.objectweb.asm.Type;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntity;
import net.zic.ascension.api.ascension.core.ecs_entity.RawEcsEntity;
import net.zic.ascension.api.ascension.core.component.EcsComponent;
import net.zic.ascension.api.ascension.core.predicate.EcsPredicate;
import net.minecraft.core.Registry;
import net.neoforged.neoforge.registries.RegistryBuilder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import com.mojang.serialization.MapCodec;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.FolderRepositorySource;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
import net.zic.ascension.impl.core.system.BaseRegistrationSystem;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.level.validation.DirectoryValidator;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NewRegistryEvent;
import net.zic.ascension.AscensionCraft;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.neoforged.neoforge.resource.JarContentsPackResources;
import net.neoforged.neoforgespi.language.IModFileInfo;

import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.nio.file.Files;
import java.util.function.UnaryOperator;
import java.nio.file.Path;
import java.util.LinkedHashMap;

public class EcsRegistries {
    private static final PackSource GLOBAL_SOURCE = PackSource.create(
            UnaryOperator.identity(),
            true);

    public static final ResourceKey<Registry<EcsComponent<?>>> COMPONENT_REGISTRY_KEY = ResourceKey
            .createRegistryKey(Identifier.fromNamespaceAndPath("ascension", "components"));

    public static final DeferredRegister<EcsComponent<?>> COMPONENTS = DeferredRegister.create(COMPONENT_REGISTRY_KEY,
            "ascension");

    public static final Registry<EcsComponent<?>> COMPONENT_REGISTRY = new RegistryBuilder<>(COMPONENT_REGISTRY_KEY)
            .sync(true).create();

    public static final ResourceKey<Registry<EcsEntity>> ECS_ENTITY_REGISTRY_KEY = ResourceKey
            .createRegistryKey(Identifier.fromNamespaceAndPath("ascension", "ecs_entities"));

    public static final DeferredRegister<EcsEntity> ECS_ENTITIES = DeferredRegister.create(ECS_ENTITY_REGISTRY_KEY,
            "ascension");

    public static final Registry<EcsEntity> ECS_ENTITY_REGISTRY = new RegistryBuilder<>(ECS_ENTITY_REGISTRY_KEY)
            .sync(true)
            .create();

    public static final Map<Identifier, RawEcsEntity> PARSED_ENTITIES = new LinkedHashMap<>();
    public static final Map<Identifier, EcsEntity> FINALIZED_ENTITIES = new LinkedHashMap<>();

    public static void init(IEventBus modEventBus) {
        AscensionCraft.LOGGER.info("Registering EcsEntities from datapacks");

        bootstrapAnnotatedTypes();

        loadEcsEntities();

        // Resolve inherited entity features
        PARSED_ENTITIES.entrySet().forEach(c -> {
            AscensionCraft.LOGGER.debug("Finalizing ecs entity: " + c.getKey());
            var finalized = c.getValue().finalize(c.getKey(), PARSED_ENTITIES);

            // We've already logged the errors, so it's fine
            if (finalized.isPresent()) {
                FINALIZED_ENTITIES.put(c.getKey(), finalized.get());
                AscensionCraft.LOGGER.debug("Registered ecs entity: " + c.getKey());
            } else {
                AscensionCraft.LOGGER.debug("Skipped registering abstract ecs entity: " + c.getKey());
            }
        });
        // run onRegister early enough to use deffered things
        FINALIZED_ENTITIES.forEach(BaseRegistrationSystem::onRegister);

        modEventBus.addListener((NewRegistryEvent event) -> {
            event.register(ECS_ENTITY_REGISTRY);
        });

        modEventBus.addListener((NewRegistryEvent event) -> {
            event.register(COMPONENT_REGISTRY);
        });

        modEventBus.addListener((RegisterEvent event) -> {
            event.register(ECS_ENTITY_REGISTRY_KEY, helper -> {
                FINALIZED_ENTITIES.forEach(helper::register);
            });
        });

        modEventBus.addListener((AddPackFindersEvent event) -> {
            Path globalPacksDir = FMLPaths.GAMEDIR.get().resolve("ascension_datapacks");

            try {
                Files.createDirectories(globalPacksDir);
            } catch (IOException e) {
                throw new RuntimeException("Failed to create ascension_datapacks folder", e);
            }

            event.addRepositorySource(new FolderRepositorySource(
                    globalPacksDir,
                    PackType.SERVER_DATA,
                    GLOBAL_SOURCE,
                    new DirectoryValidator(path -> true)));
            event.addRepositorySource(new FolderRepositorySource(
                    globalPacksDir,
                    PackType.CLIENT_RESOURCES,
                    GLOBAL_SOURCE,
                    new DirectoryValidator(path -> true)));

        });

        AscensionCraft.LOGGER.info("Finished registering EcsEntities from datapacks");
    }

    public static void loadEcsEntities() {
        Path globalPacksDir = FMLPaths.GAMEDIR.get().resolve("ascension_datapacks");

        try {
            Files.createDirectories(globalPacksDir);

            // Scan .minecraft/global_datapacks for .zip files and folders with pack.mcmeta
            PackRepository repo = new PackRepository(new FolderRepositorySource(
                    globalPacksDir,
                    PackType.SERVER_DATA,
                    PackSource.DEFAULT,
                    new DirectoryValidator(path -> true)));
            repo.reload();
            repo.setSelected(repo.getAvailableIds());

            List<PackResources> baseOpenPacks = repo.getSelectedPacks().stream()
                    .map(Pack::open).toList();

            List<PackResources> openPacks = new ArrayList<>();

            baseOpenPacks.forEach(pack -> openPacks.add(pack));

            for (IModFileInfo modFileInfo : ModList.get().getModFiles()) {
                if (modFileInfo.getMods().isEmpty()) {
                    continue;
                }

                String packId = "" + modFileInfo.getFile().getId();
                PackLocationInfo locationInfo = new PackLocationInfo(
                        packId,
                        Component.literal(packId),
                        PackSource.DEFAULT,
                        Optional.empty());

                PackResources pack = new JarContentsPackResources(locationInfo, modFileInfo.getFile().getContents(),
                        "");
                openPacks.add(pack);

            }

            try (MultiPackResourceManager manager = new MultiPackResourceManager(PackType.SERVER_DATA, openPacks)) {
                // TODO: move asencsion/ecs_entities/... into ascension
                Map<Identifier, Resource> files = manager.listResources(
                        "ascension/ecs_entities",
                        path -> path.getPath().endsWith(".json"));

                for (Map.Entry<Identifier, Resource> entry : files.entrySet()) {
                    Identifier fileLoc = entry.getKey();

                    try (Reader reader = entry.getValue().openAsReader()) {
                        AscensionCraft.LOGGER.info("Found json file: " + fileLoc);

                        JsonElement json = JsonParser.parseReader(reader);

                        Optional<RawEcsEntity> decoded = RawEcsEntity.getCodec().codec().parse(JsonOps.INSTANCE,
                                json)
                                .getOrThrow(
                                        err -> new IllegalStateException("Failed to parse " + fileLoc + ": " + err))
                                .as(RawEcsEntity.class);

                        if (decoded.isPresent()) {
                            String cleanPath = fileLoc.getPath()
                                    .substring("ascension/".length(), fileLoc.getPath().length() -
                                            ".json".length());

                            Identifier fullId = Identifier.fromNamespaceAndPath(
                                    fileLoc.getNamespace(),
                                    cleanPath);
                            AscensionCraft.LOGGER.info("Found Ecs Entity with id: " + fullId);

                            PARSED_ENTITIES.put(fullId, decoded.get());
                        }
                    }
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to load global EcsEntity datapacks", e);
        }
    }

    @SuppressWarnings("unchecked")
    public static void bootstrapAnnotatedTypes() {
        Type entityAnnotationType = Type.getType(RegisterEcsEntity.class);
        Type componentAnnotationType = Type.getType(RegisterEcsComponent.class);
        Type systemAnnotationType = Type.getType(RegisterEcsSystem.class);
        Type predicateAnnotationType = Type.getType(RegisterEcsPredicate.class);

        for (ModFileScanData scanData : ModList.get().getAllScanData()) {
            for (ModFileScanData.AnnotationData annotation : scanData.getAnnotations()) {
                if (entityAnnotationType.equals(annotation.annotationType())) {
                    try {
                        var ecsEntityClass = Class.forName(
                                annotation.memberName(),
                                true,
                                EcsRegistries.class.getClassLoader());
                        try {
                            ecsEntityClass.getMethod("bootstrap").invoke(null);
                        } catch (Exception e) {
                            AscensionCraft.LOGGER
                                    .error("Failed to register ECS entity type:" + annotation.memberName(), e);
                        }

                    } catch (ClassNotFoundException e) {
                        throw new RuntimeException("Failed to load ECS entity type: " + annotation.memberName(), e);
                    }
                }

                if (componentAnnotationType.equals(annotation.annotationType())) {
                    try {
                        Class<?> componentClass = Class.forName(
                                annotation.memberName(),
                                true,
                                EcsRegistries.class.getClassLoader());
                        try {
                            EcsComponent.registerType(
                                    (Identifier) componentClass.getMethod("getIdentifier").invoke(null),
                                    (MapCodec<? extends EcsComponent<?>>) componentClass.getMethod("getCodec")
                                            .invoke(null));

                            AscensionCraft.LOGGER.debug("Loaded Ecs component type: " + annotation.memberName());
                        } catch (Exception e) {
                            AscensionCraft.LOGGER
                                    .error("Failed to register ECS component type:" + annotation.memberName(), e);
                        }
                    } catch (ClassNotFoundException e) {
                        throw new RuntimeException("Failed to load ECS component type: " + annotation.memberName(), e);
                    }
                }

                if (predicateAnnotationType.equals(annotation.annotationType())) {
                    try {
                        Class<?> predicateClass = Class.forName(
                                annotation.memberName(),
                                true,
                                EcsRegistries.class.getClassLoader());
                        try {
                            EcsPredicate.registerType(
                                    (Identifier) predicateClass.getMethod("getIdentifier").invoke(null),
                                    (MapCodec<? extends EcsPredicate>) predicateClass.getMethod("getCodec")
                                            .invoke(null));

                            AscensionCraft.LOGGER.debug("Loaded Ecs predicate type: " + annotation.memberName());
                        } catch (Exception e) {
                            AscensionCraft.LOGGER
                                    .error("Failed to register ECS predicate type:" + annotation.memberName(), e);
                        }
                    } catch (ClassNotFoundException e) {
                        throw new RuntimeException("Failed to load ECS component type: " + annotation.memberName(), e);
                    }
                }

                if (systemAnnotationType.equals(annotation.annotationType())) {
                    try {
                        var systemClass = Class.forName(
                                annotation.memberName(),
                                true,
                                EcsRegistries.class.getClassLoader());

                        try {
                            systemClass.getDeclaredConstructor().newInstance();
                        } catch (Exception e) {
                            AscensionCraft.LOGGER.error(
                                    "Failed to construct a system registration class: " + annotation.memberName(), e);
                        }
                    } catch (ClassNotFoundException e) {
                        throw new RuntimeException("Failed to load ECS component type: " + annotation.memberName(), e);
                    }
                }
            }
        }
    }
}
