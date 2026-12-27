package dev.glacierlabs.glaciertabletop.api;

import dev.glacierlabs.glaciertabletop.api.exception.FeatureUnavailableException;

/**
 * Common lifecycle contract for APIs backed by a GlacierTabletop module.
 *
 * <p>Feature handles may be retained across module toggles. While the module
 * is disabled, {@link #isAvailable()} returns {@code false} and its operations
 * throw {@link FeatureUnavailableException}.</p>
 */
public interface FeatureApi {

    /**
     * Reports whether the backing module is enabled and ready.
     *
     * @return {@code true} if feature operations are currently available
     * @throws IllegalStateException if called off the Bukkit primary thread
     */
    boolean isAvailable();
}
