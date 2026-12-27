package dev.glacierlabs.glaciertabletop.api.event;

import dev.glacierlabs.glaciertabletop.api.model.ModuleInfo;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

import java.util.Objects;

/**
 * Published after a module is enabled at runtime.
 *
 * <p>The module is ready when listeners receive this synchronous,
 * non-cancellable event. Startup module activation does not publish it.</p>
 *
 * @since 1.0.0
 */
public final class GlacierTabletopModuleEnabledEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();
    private final ModuleInfo module;

    /**
     * Creates an event for an enabled module snapshot.
     *
     * @param module enabled module snapshot
     * @throws NullPointerException if {@code module} is {@code null}
     * @throws IllegalArgumentException if the snapshot is not enabled
     */
    public GlacierTabletopModuleEnabledEvent(ModuleInfo module) {
        this.module = Objects.requireNonNull(module, "module");
        if (!module.isEnabled()) {
            throw new IllegalArgumentException("An enabled event requires an enabled module snapshot");
        }
    }

    /**
     * Returns the enabled module snapshot.
     *
     * @return enabled module; its captured enabled state is {@code true}
     */
    public ModuleInfo getModule() {
        return module;
    }

    /**
     * {@inheritDoc}
     *
     */
    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    /**
     * Returns this event type's Bukkit handler list.
     *
     * @return the handler list
     */
    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
