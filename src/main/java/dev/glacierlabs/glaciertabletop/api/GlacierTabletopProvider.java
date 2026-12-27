package dev.glacierlabs.glaciertabletop.api;

import org.bukkit.Bukkit;

import java.util.Optional;

/**
 * Resolves GlacierTabletop's API from Bukkit's service registry.
 *
 * <p>Plugins with a hard dependency can call {@link #get()} from
 * {@code onEnable}. An optional integration must first check for GlacierTabletop
 * from a class that does not reference this API, then load its integration
 * class. A soft dependency alone cannot make these classes available when
 * GlacierTabletop is absent.</p>
 *
 * <p>Compile against GlacierTabletop as a provided dependency. Do not shade API
 * classes into the consuming plugin.</p>
 */
public final class GlacierTabletopProvider {

    private GlacierTabletopProvider() {
    }

    /**
     * Looks up the registered service without throwing when none is available.
     *
     * <p>This method is only safe to call after GlacierTabletop's classes are known
     * to be present. It does not replace the plugin check required by an
     * optional integration.</p>
     *
     * @return the API service, or an empty optional if no service is registered
     */
    public static Optional<GlacierTabletopApi> getIfPresent() {
        return Optional.ofNullable(Bukkit.getServicesManager().load(GlacierTabletopApi.class));
    }

    /**
     * Returns the registered API.
     *
     * @return the API service
     * @throws IllegalStateException if GlacierTabletop has not registered the service
     */
    public static GlacierTabletopApi get() {
        return getIfPresent().orElseThrow(() -> new IllegalStateException(
                "GlacierTabletop's API is not registered. Check the dependency and do not shade its API classes."
        ));
    }
}
