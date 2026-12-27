package dev.glacierlabs.glaciertabletop.runtime.util.gui;

import org.bukkit.configuration.ConfigurationSection;

public final class MenuFrame {
    public static final String FILLER_MATERIAL = "LIGHT_GRAY_STAINED_GLASS_PANE";
    public static final String BORDER_MATERIAL = "GRAY_STAINED_GLASS_PANE";
    public static final String BLANK_NAME = " ";

    public final boolean fillerEnabled;
    public final String fillerMaterial;
    public final String fillerName;
    public final boolean borderEnabled;
    public final String borderMaterial;
    public final String borderName;

    private MenuFrame(boolean fillerEnabled, String fillerMaterial, String fillerName,
                      boolean borderEnabled, String borderMaterial, String borderName) {
        this.fillerEnabled = fillerEnabled;
        this.fillerMaterial = fillerMaterial;
        this.fillerName = fillerName;
        this.borderEnabled = borderEnabled;
        this.borderMaterial = borderMaterial;
        this.borderName = borderName;
    }

    public static MenuFrame read(ConfigurationSection config, String path) {
        String base = path == null || path.isEmpty() ? "" : path + ".";
        return new MenuFrame(
                config.getBoolean(base + "filler.enabled", true),
                config.getString(base + "filler.material", FILLER_MATERIAL),
                config.getString(base + "filler.name", BLANK_NAME),
                config.getBoolean(base + "border.enabled", true),
                config.getString(base + "border.material", BORDER_MATERIAL),
                config.getString(base + "border.name", BLANK_NAME));
    }

}
