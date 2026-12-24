package net.zic.ascension.api.ascension.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntity;
import net.zic.ascension.api.ascension.core.component.EcsComponent;
import net.zic.ascension.api.ascension.datapack.ecs_entity.EcsEntityType;
import net.minecraft.core.Registry;
import net.neoforged.neoforge.registries.RegistryBuilder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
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
import net.neoforged.neoforge.registries.RegisterEvent;

import java.io.Reader;
import java.nio.file.Files;
import java.util.function.UnaryOperator;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.io.IOException;
import java.util.Map;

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

    private static final Map<Identifier, EcsEntity> PARSED_ENTITIES = new LinkedHashMap<>();

    public static void init(IEventBus modEventBus) {
        loadEcsEntities();

        modEventBus.addListener((NewRegistryEvent event) -> {
            event.register(ECS_ENTITY_REGISTRY);
        });

        modEventBus.addListener((NewRegistryEvent event) -> {
            event.register(COMPONENT_REGISTRY);
        });

        modEventBus.addListener((RegisterEvent event) -> {
            event.register(ECS_ENTITY_REGISTRY_KEY, helper -> {
                PARSED_ENTITIES.forEach(helper::register);
                PARSED_ENTITIES.forEach(BaseRegistrationSystem::onRegister);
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
    }

    public static void loadEcsEntities() {
        Path globalPacksDir = FMLPaths.GAMEDIR.get().resolve("global_datapacks");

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

            List<PackResources> openPacks = repo.getSelectedPacks().stream()
                    .map(Pack::open)
                    .toList();

            try (MultiPackResourceManager manager = new MultiPackResourceManager(PackType.SERVER_DATA, openPacks)) {
                // TODO: move asencsion/ecs_entities/... into ascension
                Map<Identifier, Resource> files = manager.listResources(
                        "ascension/ecs_entities",
                        path -> path.getPath().endsWith(".json"));

                for (Map.Entry<Identifier, Resource> entry : files.entrySet()) {
                    Identifier fileLoc = entry.getKey();

                    try (Reader reader = entry.getValue().openAsReader()) {
                        JsonElement json = JsonParser.parseReader(reader);

                        EcsEntity decoded = EcsEntityType.ECS_ENTITY_CODEC.parse(JsonOps.INSTANCE, json)
                                .getOrThrow(
                                        err -> new IllegalStateException("Failed to parse " + fileLoc + ": " + err));

                        String cleanPath = fileLoc.getPath()
                                .substring("ecs_entities/".length(), fileLoc.getPath().length() - ".json".length());

                        Identifier fullId = Identifier.fromNamespaceAndPath(
                                fileLoc.getNamespace(),
                                cleanPath);

                        PARSED_ENTITIES.put(fullId, decoded);
                    }
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to load global EcsEntity datapacks from " + globalPacksDir, e);
        }
    }
}
