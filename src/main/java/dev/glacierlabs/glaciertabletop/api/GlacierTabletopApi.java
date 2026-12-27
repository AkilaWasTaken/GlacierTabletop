package dev.glacierlabs.glaciertabletop.api;

import dev.glacierlabs.glaciertabletop.api.model.ModuleInfo;

import java.util.List;
import java.util.Optional;

/**
 * Public entry point for GlacierTabletop integrations.
 *
 * <p>Obtain the registered service through {@link GlacierTabletopProvider}. The API
 * exposes immutable module snapshots and small feature interfaces; internal
 * managers and configuration objects are deliberately not part of the
 * contract.</p>
 *
 * <p>Call these methods on the Bukkit primary thread. The service remains
 * valid until GlacierTabletop is disabled.</p>
 */
public interface GlacierTabletopApi {

    /**
     * API contract version implemented by this artifact.
     *
     * <p>This is independent of the GlacierTabletop plugin version.</p>
     */
    String API_VERSION = "1.0.0";

    /**
     * Returns the API contract version implemented by the running plugin.
     *
     * @return the API version, such as {@code 1.0.0}
     * @throws IllegalStateException if called off the primary thread or after
     *                               GlacierTabletop has been disabled
     */
    String getApiVersion();

    /**
     * Returns the installed GlacierTabletop plugin version.
     *
     * @return the version declared in GlacierTabletop's {@code plugin.yml}
     * @throws IllegalStateException if called off the primary thread or after
     *                               GlacierTabletop has been disabled
     */
    String getPluginVersion();

    /**
     * Takes a snapshot of all registered modules in registration order.
     *
     * @return an unmodifiable list of module snapshots
     * @throws IllegalStateException if called off the primary thread or after
     *                               GlacierTabletop has been disabled
     */
    List<ModuleInfo> getModules();

    /**
     * Looks up a registered module by ID. Matching ignores case and surrounding
     * whitespace. Constants for the bundled modules are available in
     * {@link ModuleIds}.
     *
     * @param moduleId module ID to find
     * @return the module snapshot, or an empty optional for an unknown ID
     * @throws NullPointerException if {@code moduleId} is {@code null}
     * @throws IllegalStateException if called off the primary thread or after
     *                               GlacierTabletop has been disabled
     */
    Optional<ModuleInfo> getModule(String moduleId);

    /**
     * Reports whether a registered module is enabled. Matching ignores case
     * and surrounding whitespace.
     *
     * @param moduleId module ID to check
     * @return {@code true} if the module is registered and enabled
     * @throws NullPointerException if {@code moduleId} is {@code null}
     * @throws IllegalStateException if called off the primary thread or after
     *                               GlacierTabletop has been disabled
     */
    boolean isModuleEnabled(String moduleId);

    /**
     * Returns the games, tables and records API.
     *
     * @return the feature, or an empty optional while the {@code tables} module is off
     * @throws IllegalStateException if called off the primary thread or after
     *                               GlacierTabletop has been disabled
     */
    Optional<TabletopApi> getTabletopApi();
}
