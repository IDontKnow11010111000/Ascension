package net.zic.ascension.api.ascension.event.path;

import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.Identifier;
import net.zic.ascension.api.ascension.core.CoreRegistries;
import net.zic.ascension.api.ascension.core.path.Path;
import net.zic.ascension.api.ascension.core.path.PathInstance;
import net.zic.ascension.api.rpg_engine.source.OriginSource;
import net.zic.ascension.api.rpg_engine.source.OriginSourceEvent;

public abstract class PathEvent extends OriginSourceEvent {
    private final Identifier path;
    private final PathInstance<?> data;

    protected PathEvent(Identifier path, PathInstance<?> data, OriginSource source) {
        super(source);
        this.path = path;
        this.data = data;
    }

    public Identifier getPathIdentifier() {
        return path;
    }

    public Path<?> getPath(RegistryAccess access) {
        return CoreRegistries.PATH_REGISTRY.get(access).getValue(path);
    }

    public PathInstance<?> getPathInstance() {
        return data;
    }
}
