package dev.glacierlabs.glaciertabletop.runtime.modules.core;

import dev.glacierlabs.glaciertabletop.runtime.util.DurationParser;
import dev.glacierlabs.glaciertabletop.runtime.util.gui.MenuFrame;
import org.bukkit.configuration.file.FileConfiguration;

final class CoreConfig {
    final int cooldownSeconds;
    final String enableAllPermission;
    final String disableAllPermission;
    final Help help;
    final Menu menu;

    private CoreConfig(FileConfiguration config) {
        cooldownSeconds = DurationParser.seconds(config.get("general.cooldown"), 3);
        enableAllPermission = config.getString("general.permissions.enable-all", "glaciertabletop.manage.core.enableall");
        disableAllPermission = config.getString("general.permissions.disable-all", "glaciertabletop.manage.core.disableall");
        help = new Help(config);
        menu = new Menu(config);
    }

    static CoreConfig load(FileConfiguration config) {
        return new CoreConfig(config);
    }

    static final class Help {
        final int perPage;
        final boolean showUsage;
        final boolean clickable;
        final boolean showAliases;

        private Help(FileConfiguration config) {
            perPage = Math.max(1, config.getInt("general.help.per-page", 8));
            showUsage = config.getBoolean("general.help.show-usage", true);
            clickable = config.getBoolean("general.help.clickable", true);
            showAliases = config.getBoolean("general.help.show-aliases", false);
        }
    }

    static final class Menu {
        private static final int DEFAULT_SIZE = 54;

        final int size;
        final int itemsPerPage;
        final boolean enabledGlow;
        final boolean moduleIcons;
        final boolean hidePagerWhenSingle;
        final MenuFrame frame;
        final String enabledMaterial;
        final String disabledMaterial;
        final String failedMaterial;
        final String requiredMaterial;
        final String overviewMaterial;
        final String refreshMaterial;
        final String filterMaterial;
        final String sortMaterial;
        final String previousMaterial;
        final String nextMaterial;
        final String closeMaterial;
        final String enableAllMaterial;
        final String disableAllMaterial;
        final String successSound;
        final String denySound;

        private Menu(FileConfiguration config) {
            int configured = config.getInt("gui.size", DEFAULT_SIZE);
            size = configured >= 36 && configured <= 54 && configured % 9 == 0 ? configured : DEFAULT_SIZE;
            itemsPerPage = parseItemsPerPage(config.getString("gui.items-per-page", "AUTO"));
            enabledGlow = config.getBoolean("gui.enabled-glow", true);
            moduleIcons = config.getBoolean("gui.module-icons", true);
            hidePagerWhenSingle = config.getBoolean("gui.hide-pager-when-single", true);
            frame = MenuFrame.read(config, "gui");
            enabledMaterial = config.getString("gui.materials.enabled", "LIGHT_BLUE_DYE");
            disabledMaterial = config.getString("gui.materials.disabled", "GRAY_DYE");
            failedMaterial = config.getString("gui.materials.failed", "BARRIER");
            requiredMaterial = config.getString("gui.materials.required", "COMMAND_BLOCK");
            overviewMaterial = config.getString("gui.materials.overview", "COMPASS");
            refreshMaterial = config.getString("gui.materials.refresh", "PRISMARINE_CRYSTALS");
            filterMaterial = config.getString("gui.materials.filter", "HOPPER");
            sortMaterial = config.getString("gui.materials.sort", "COMPARATOR");
            previousMaterial = config.getString("gui.materials.previous", "ARROW");
            nextMaterial = config.getString("gui.materials.next", "ARROW");
            closeMaterial = config.getString("gui.materials.close", "BARRIER");
            enableAllMaterial = config.getString("gui.materials.enable-all", "LIGHT_BLUE_WOOL");
            disableAllMaterial = config.getString("gui.materials.disable-all", "GRAY_WOOL");
            successSound = config.getString("gui.sounds.success", "UI_BUTTON_CLICK");
            denySound = config.getString("gui.sounds.deny", "ENTITY_VILLAGER_NO");
        }

        private static int parseItemsPerPage(String raw) {
            if (raw == null || "AUTO".equalsIgnoreCase(raw.trim())) {
                return 0;
            }
            try {
                return Math.max(0, Integer.parseInt(raw.trim()));
            } catch (NumberFormatException ignored) {
                return 0;
            }
        }
    }
}
