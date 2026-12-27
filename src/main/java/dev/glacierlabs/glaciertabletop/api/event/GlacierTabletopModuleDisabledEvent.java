package dev.glacierlabs.glaciertabletop.api.event;

import dev.glacierlabs.glaciertabletop.api.model.ModuleInfo;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

import java.util.Objects;

/**
 * Published after a module is disabled at runtime.
 *
 * <p>GlacierTabletop releases the module's commands, listeners, tasks, and feature
 * state before listeners receive this synchronous, non-cancellable event.
 * Server shutdown does not publish it.</p>
 *
 * @since 1.0.0
 */
public final class GlacierTabletopModuleDisabledEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();
    private final ModuleInfo module;

    /**
     * Creates an event for a disabled module snapshot.
     *
     * @param module disabled module snapshot
     * @throws NullPointerException if {@code module} is {@code null}
     * @throws IllegalArgumentException if the snapshot is enabled
     */
    public GlacierTabletopModuleDisabledEvent(ModuleInfo module) {
        this.module = Objects.requireNonNull(module, "module");
        if (module.isEnabled()) {
            throw new IllegalArgumentException("A disabled event requires a disabled module snapshot");
        }
    }

    /**
     * Returns the disabled module snapshot.
     *
     * @return disabled module; its captured enabled state is {@code false}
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
