package net.zic.ascension.api.ascension.core;

import com.google.gson.JsonElement;
import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.language.ModFileScanData;
import org.objectweb.asm.Type;
import com.google.gson.JsonParser;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntity;
import net.zic.ascension.api.ascension.core.ecs_entity.EvolutionGraph;
import net.zic.ascension.api.ascension.core.ecs_entity.RawEcsEntity;
import net.zic.ascension.api.ascension.core.component.EcsComponent;
import net.zic.ascension.api.ascension.core.predicate.EcsPredicate;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import net.neoforged.neoforge.registries.NewRegistryEvent;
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
import net.zic.ascension.AscensionCraft;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.neoforged.neoforge.resource.JarContentsPackResources;
import net.neoforged.neoforgespi.language.IModFileInfo;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Optional;
import java.nio.file.Files;
import java.util.function.UnaryOperator;
import java.nio.file.Path;
import java.util.LinkedHashMap;

public class EcsRegistries {
    private static final PackSource GLOBAL_SOURCE = PackSource.create(
            UnaryOperator.identity(),
            true);

    public static final ResourceKey<Registry<EcsPredicate>> PREDICATE_REGISTRY_KEY = ResourceKey
            .createRegistryKey(AscensionCraft.prefix("predicate"));
    public static final Registry<EcsPredicate> PREDICATE_REGISTRY = new RegistryBuilder<>(PREDICATE_REGISTRY_KEY)
            .sync(true).create();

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
    public static final Map<Identifier, EcsPredicate> FINALIZED_PREDICATES = new LinkedHashMap<>();

    public static void init(IEventBus modEventBus) {
        AscensionCraft.LOGGER.info("Registering EcsEntities from datapacks");

        bootstrapAnnotatedTypes();

        loadGlobalDatapacks();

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

        EvolutionGraph.rebuild(FINALIZED_ENTITIES);
        // run onRegister early enough to use deffered things
        FINALIZED_ENTITIES.forEach(BaseRegistrationSystem::onRegister);

        modEventBus.addListener((NewRegistryEvent event) -> {
            event.register(ECS_ENTITY_REGISTRY);
            event.register(COMPONENT_REGISTRY);
            event.register(PREDICATE_REGISTRY);
        });

        modEventBus.addListener((RegisterEvent event) -> {
            event.register(PREDICATE_REGISTRY_KEY, helper -> {
                FINALIZED_PREDICATES.forEach(helper::register);
            });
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

    public static void loadGlobalDatapacks() {
        Path globalPacksDir = FMLPaths.GAMEDIR.get().resolve("ascension_datapacks");

        try {
            Files.createDirectories(globalPacksDir);

            PackRepository repo = new PackRepository(new FolderRepositorySource(
                    globalPacksDir,
                    PackType.SERVER_DATA,
                    PackSource.DEFAULT,
                    new DirectoryValidator(path -> true)));
            repo.reload();
            repo.setSelected(repo.getAvailableIds());

            List<PackResources> openPacks = new ArrayList<>(repo.getSelectedPacks().stream()
                    .map(Pack::open).toList());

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

                openPacks.add(new JarContentsPackResources(locationInfo, modFileInfo.getFile().getContents(), ""));
            }

            try (MultiPackResourceManager manager = new MultiPackResourceManager(PackType.SERVER_DATA, openPacks)) {
                // 1. Load & topologically resolve standalone predicates first
                loadPredicates(manager);

                // 2. Load EcsEntities (which can reference FINALIZED_PREDICATES via {"id":
                // "..."})
                Map<Identifier, Resource> files = manager.listResources(
                        "ascension/ecs_entities",
                        path -> path.getPath().endsWith(".json"));

                for (Map.Entry<Identifier, Resource> entry : files.entrySet()) {
                    Identifier fileLoc = entry.getKey();

                    try (Reader reader = entry.getValue().openAsReader()) {
                        AscensionCraft.LOGGER.info("Found json file: " + fileLoc);

                        JsonElement json = JsonParser.parseReader(reader);

                        Optional<RawEcsEntity> decoded = RawEcsEntity.getCodec().codec().parse(JsonOps.INSTANCE, json)
                                .getOrThrow(err -> new IllegalStateException("Failed to parse " + fileLoc + ": " + err))
                                .as(RawEcsEntity.class);

                        if (decoded.isPresent()) {
                            String cleanPath = fileLoc.getPath()
                                    .substring("ascension/".length(), fileLoc.getPath().length() - ".json".length());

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

    public static void loadPredicates(ResourceManager resourceManager) {
        Map<Identifier, JsonElement> rawJsons = new LinkedHashMap<>();
        for (Map.Entry<Identifier, Resource> entry : resourceManager.listResources(
                "ascension/predicate", path -> path.getPath().endsWith(".json")).entrySet()) {
            Identifier fileId = entry.getKey();
            // Strip "ascension/" prefix and ".json" suffix -> <ns>:predicate/<path>
            String cleanPath = fileId.getPath()
                    .substring("ascension/".length(), fileId.getPath().length() - ".json".length());
            Identifier id = Identifier.fromNamespaceAndPath(fileId.getNamespace(), cleanPath);

            try (Reader reader = entry.getValue().openAsReader()) {
                rawJsons.put(id, JsonParser.parseReader(reader));
            } catch (Exception e) {
                AscensionCraft.LOGGER.error("Failed to read predicate JSON {}: {}", id, e.getMessage());
            }
        }

        Set<Identifier> resolvingChain = new HashSet<>();
        for (Identifier id : rawJsons.keySet()) {
            resolveAndRegisterPredicate(id, rawJsons, resolvingChain);
        }
    }

    private static @Nullable EcsPredicate resolveAndRegisterPredicate(
            Identifier id,
            Map<Identifier, JsonElement> rawJsons,
            Set<Identifier> resolvingChain) {
        // Already registered in a previous recursive branch
        EcsPredicate existing = FINALIZED_PREDICATES.get(id);
        if (existing != null) {
            return existing;
        }

        JsonElement json = rawJsons.get(id);
        if (json == null) {
            AscensionCraft.LOGGER.error("Referenced predicate does not exist: {}", id);
            return null;
        }

        if (!resolvingChain.add(id)) {
            AscensionCraft.LOGGER.error("Circular predicate reference detected involving: {}", id);
            return null;
        }

        try {
            // Resolve any {"id": "..."} dependencies referenced inside this JSON before
            // decoding
            for (Identifier depId : collectReferencedPredicateIds(json)) {
                resolveAndRegisterPredicate(depId, rawJsons, resolvingChain);
            }

            // Decode using full EcsPredicate.CODEC so nested {"id": "..."} references
            // resolve from PREDICATE_REGISTRY
            EcsPredicate predicate = EcsPredicate.CODEC
                    .parse(JsonOps.INSTANCE, json)
                    .getOrThrow(msg -> new IllegalStateException("Invalid predicate " + id + ": " + msg));
            FINALIZED_PREDICATES.put(id, predicate);
            return predicate;
        } catch (Exception e) {
            AscensionCraft.LOGGER.error("Failed to parse predicate {}: {}", id, e.getMessage());
            return null;
        } finally {
            resolvingChain.remove(id);
        }
    }

    /**
     * Walks a JSON tree and collects all Identifiers declared under any `"id"`
     * object field
     * (used to resolve predicate dependencies in topological order before
     * decoding).
     */
    private static List<Identifier> collectReferencedPredicateIds(JsonElement element) {
        List<Identifier> ids = new ArrayList<>();
        collectIdsRecursive(element, ids);
        return ids;
    }

    private static void collectIdsRecursive(JsonElement element, List<Identifier> out) {
        if (element == null || element.isJsonNull()) {
            return;
        }
        if (element.isJsonObject()) {
            JsonObject obj = element.getAsJsonObject();
            if (obj.has("id") && obj.get("id").isJsonPrimitive() && obj.get("id").getAsJsonPrimitive().isString()) {
                Identifier parsed = Identifier.tryParse(obj.get("id").getAsString());
                if (parsed != null) {
                    out.add(parsed);
                }
            }
            for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
                collectIdsRecursive(entry.getValue(), out);
            }
        } else if (element.isJsonArray()) {
            for (JsonElement item : element.getAsJsonArray()) {
                collectIdsRecursive(item, out);
            }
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

    public static @Nullable EcsPredicate getPredicate(Identifier id) {
        EcsPredicate finalized = FINALIZED_PREDICATES.get(id);
        return finalized != null ? finalized : PREDICATE_REGISTRY.getValue(id);
    }

    public static @Nullable Identifier getPredicateKey(EcsPredicate predicate) {
        for (Map.Entry<Identifier, EcsPredicate> entry : FINALIZED_PREDICATES.entrySet()) {
            if (entry.getValue() == predicate) {
                return entry.getKey();
            }
        }
        return PREDICATE_REGISTRY.getKey(predicate);
    }

}
