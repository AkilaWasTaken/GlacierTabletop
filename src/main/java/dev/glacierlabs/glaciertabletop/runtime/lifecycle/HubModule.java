package dev.glacierlabs.glaciertabletop.runtime.lifecycle;

import org.bukkit.Material;

public interface HubModule {
    String getId();

    String getName();

    String getDescription();

    String getVersion();

    void enable(ModuleContext context) throws Exception;

    void disable() throws Exception;

    default boolean isForced() {
        return false;
    }

    default Material icon() {
        return null;
    }
}
