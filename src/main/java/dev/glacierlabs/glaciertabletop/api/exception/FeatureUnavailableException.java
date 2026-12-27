package dev.glacierlabs.glaciertabletop.api.exception;

import java.util.Locale;
import java.util.Objects;

/**
 * Thrown when a feature operation is called while its module is unavailable.
 */
public class FeatureUnavailableException extends IllegalStateException {

    private static final long serialVersionUID = 1L;

    /**
     * Canonical ID of the unavailable module.
     *
     * @serial canonical ID of the module that was unavailable
     */
    private final String moduleId;

    /**
     * Creates the exception for a module-backed feature.
     *
     * @param moduleId ID of the unavailable module
     * @throws NullPointerException if {@code moduleId} is {@code null}
     * @throws IllegalArgumentException if {@code moduleId} is blank
     */
    public FeatureUnavailableException(String moduleId) {
        super(message(moduleId));
        this.moduleId = normalize(moduleId);
    }

    /**
     * Returns the unavailable module's canonical ID.
     *
     * @return the lowercase module ID
     */
    public String getModuleId() {
        return moduleId;
    }

    private static String message(String moduleId) {
        return "The GlacierTabletop module '" + normalize(moduleId) + "' is not enabled.";
    }

    private static String normalize(String moduleId) {
        String normalized = Objects.requireNonNull(moduleId, "moduleId")
                .trim()
                .toLowerCase(Locale.ROOT);
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("moduleId cannot be blank");
        }
        return normalized;
    }
}
