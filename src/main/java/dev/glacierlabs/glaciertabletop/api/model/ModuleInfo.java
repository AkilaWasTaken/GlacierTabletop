package dev.glacierlabs.glaciertabletop.api.model;

import java.util.Locale;
import java.util.Objects;

/**
 * Immutable metadata and state captured for one GlacierTabletop module.
 *
 * <p>The enabled flag is a snapshot; it does not change if the module is
 * toggled later. Equality includes every field.</p>
 */
public final class ModuleInfo {

    private final String id;
    private final String displayName;
    private final String description;
    private final String version;
    private final boolean enabled;
    private final boolean forced;
    private final boolean toggleable;

    /**
     * Creates a module snapshot.
     *
     * @param id module ID; trimmed and stored in lowercase
     * @param displayName name shown to players and administrators
     * @param description module description
     * @param version module version
     * @param enabled whether the module was enabled when this snapshot was taken
     * @param forced whether GlacierTabletop requires the module to remain enabled
     * @param toggleable whether administrators may toggle the module at runtime
     * @throws NullPointerException if a text value is {@code null}
     * @throws IllegalArgumentException if {@code id}, {@code displayName}, or
     *                                  {@code version} is blank
     */
    public ModuleInfo(String id, String displayName, String description, String version,
                      boolean enabled, boolean forced, boolean toggleable) {
        this.id = requireText(id, "id").toLowerCase(Locale.ROOT);
        this.displayName = requireText(displayName, "displayName");
        this.description = Objects.requireNonNull(description, "description");
        this.version = requireText(version, "version");
        this.enabled = enabled;
        this.forced = forced;
        this.toggleable = toggleable;
    }

    /**
     * Returns the canonical lowercase module ID.
     *
     * @return the module ID
     */
    public String getId() {
        return id;
    }

    /**
     * Returns the module's display name.
     *
     * @return the display name
     */
    public String getDisplayName() {
        return displayName;
    }

    /**
     * Returns the module description.
     *
     * @return the description
     */
    public String getDescription() {
        return description;
    }

    /**
     * Returns the module version.
     *
     * @return the module version
     */
    public String getVersion() {
        return version;
    }

    /**
     * Returns the enabled state captured in this snapshot.
     *
     * @return {@code true} if the module was enabled
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Reports whether GlacierTabletop requires this module to remain enabled.
     *
     * @return {@code true} if the module is required
     */
    public boolean isForced() {
        return forced;
    }

    /**
     * Reports whether administrators may toggle the module at runtime.
     *
     * @return {@code true} if runtime toggling is allowed
     */
    public boolean isToggleable() {
        return toggleable;
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException(name + " cannot be blank");
        }
        return trimmed;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof ModuleInfo)) return false;
        ModuleInfo that = (ModuleInfo) other;
        return enabled == that.enabled
                && forced == that.forced
                && toggleable == that.toggleable
                && id.equals(that.id)
                && displayName.equals(that.displayName)
                && description.equals(that.description)
                && version.equals(that.version);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, displayName, description, version, enabled, forced, toggleable);
    }

    @Override
    public String toString() {
        return "ModuleInfo{" +
                "id='" + id + '\'' +
                ", displayName='" + displayName + '\'' +
                ", version='" + version + '\'' +
                ", enabled=" + enabled +
                ", forced=" + forced +
                ", toggleable=" + toggleable +
                '}';
    }
}
