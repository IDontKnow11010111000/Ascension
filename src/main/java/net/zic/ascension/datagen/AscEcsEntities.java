package net.zic.ascension.datagen;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.Registry;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.locating.IModFile;
import net.zic.ascension.api.ascension.core.ecs_entity.EcsEntity;
import net.zic.ascension.AscensionCraft;
import net.zic.ascension.api.ascension.core.EcsRegistries;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.stream.Stream;

public class AscEcsEntities {
    public static void bootstrap(BootstrapContext<EcsEntity> context) {
        IModFile modFile = ModList.get().getModFileById(AscensionCraft.MOD_ID).getFile();
        Path rootFolder = Paths.get(modFile.getFilePath().toString(), "assets", "ascension");

        if (!Files.exists(rootFolder)) {
            return;
        }

        HolderLookup.Provider holderLookupProvider = (HolderLookup.Provider) context
                .holderLookup(EcsRegistries.ECS_ENTITY_REGISTRY.key()).get();
        RegistryOps<JsonElement> registryOps = RegistryOps
                .create(
                        JsonOps.INSTANCE, holderLookupProvider);

        try (Stream<Path> paths = Files.walk(rootFolder)) {
            paths.filter(Files::isRegularFile)
                    .filter(path -> path.toString().endsWith(".json"))
                    .forEach(path -> {
                        String relativePath = rootFolder.relativize(path).toString()
                                .replace('\\', '/')
                                .replaceAll("\\.json$", "");

                        Identifier id = Identifier.fromNamespaceAndPath(AscensionCraft.MOD_ID,
                                relativePath);
                        ResourceKey<EcsEntity> key = ResourceKey.create(EcsRegistries.ECS_ENTITY_REGISTRY.key(), id);

                        // TODO: generic over EcsEntity classes?
                        try (Reader reader = Files.newBufferedReader(path)) {
                            JsonElement json = JsonParser.parseReader(reader);
                            EcsEntity entity = EcsEntity.CODEC.parse(registryOps, json)
                                    .getOrThrow(err -> new IllegalStateException("Failed to parse " + id + ": " + err))
                                    .as(EcsEntity.class).get();

                            context.register(key, entity);
                        } catch (IOException e) {
                            throw new UncheckedIOException("Failed to read " + path, e);
                        }
                    });
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to walk " + rootFolder, e);
        }
    }
}
