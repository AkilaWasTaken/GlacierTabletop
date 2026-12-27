package dev.glacierlabs.glaciertabletop.runtime.modules.core;

import dev.glacierlabs.glaciertabletop.runtime.platform.Names;
import dev.glacierlabs.glaciertabletop.runtime.util.gui.AbstractFramedMenu;
import fr.mrmicky.fastinv.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

final class ModulesMenu extends AbstractFramedMenu {
    private static final long CLICK_COOLDOWN_NANOS = 200_000_000L;
    private static final int OVERVIEW_SLOT = 4;

    private final Plugin plugin;
    private final CoreConfig config;
    private final CoreConfig.Menu layout;
    private final CoreText lang;
    private final ModuleAdminService administration;
    private final StatusSubCommand details;
    private final int rows;
    private final List<Integer> contentSlots;

    private ModulesMenuState state = ModulesMenuState.initial();

    private ModulesMenu(Plugin plugin, CoreConfig config, CoreText lang, ModuleAdminService administration,
                        StatusSubCommand details, Player viewer) {
        super(config.menu.size, lang.renderer().render(viewer, lang.raw("gui.title", "&#A0B4C8&l✦ GlacierTabletop &#647F9C» &#E2E8F0Modules")),
                lang.renderer(), viewer, config.menu.frame);
        this.plugin = plugin;
        this.config = config;
        this.layout = config.menu;
        this.lang = lang;
        this.administration = administration;
        this.details = details;
        this.rows = getInventory().getSize() / SLOTS_PER_ROW;
        this.contentSlots = gridSlots(1, rows - 2);
        draw();
    }

    static void open(Plugin plugin, CoreConfig config, CoreText lang, ModuleAdminService administration,
                     StatusSubCommand details, Player viewer) {
        new ModulesMenu(plugin, config, lang, administration, details, viewer).open(viewer);
    }

    private void draw() {
        List<ModuleAdminService.Entry> all = administration.entries();
        List<ModuleAdminService.Entry> visible = new ArrayList<>();
        for (ModuleAdminService.Entry entry : all) {
            if (state.filter.includes(entry)) {
                visible.add(entry);
            }
        }
        visible.sort(state.sort == ModulesMenuState.Sort.NAME ? ModuleAdminService.byName() : ModuleAdminService.byState());
        int perPage = layout.itemsPerPage <= 0 ? contentSlots.size() : Math.min(layout.itemsPerPage, contentSlots.size());
        int pages = totalPages(visible.size(), perPage);
        state = state.clampPage(pages);

        clearItems();
        applyFiller();
        applyBorder(hollowBorderSlots(rows));
        drawOverview(all, pages);
        int start = (state.page - 1) * perPage;
        for (int index = 0; index < perPage && start + index < visible.size(); index++) {
            drawModule(contentSlots.get(index), visible.get(start + index));
        }
        drawFooter(pages);
    }

    private void drawOverview(List<ModuleAdminService.Entry> all, int pages) {
        int running = 0;
        int failed = 0;
        for (ModuleAdminService.Entry entry : all) {
            if (entry.state == ModuleAdminService.State.RUNNING) {
                running++;
            } else if (entry.state == ModuleAdminService.State.FAILED) {
                failed++;
            }
        }
        String[] tokens = {
                "{running}", String.valueOf(running),
                "{stopped}", String.valueOf(all.size() - running - failed),
                "{failed}", String.valueOf(failed),
                "{total}", String.valueOf(all.size()),
                "{filter}", filterLabel(),
                "{sort}", sortLabel(),
                "{page}", String.valueOf(state.page),
                "{pages}", String.valueOf(pages)
        };
        setItem(OVERVIEW_SLOT, new ItemBuilder(material(layout.overviewMaterial, Material.COMPASS))
                .name(render(lang.raw("gui.overview-name", "&#A0B4C8&lModule Overview", tokens)))
                .lore(renderList(lang.rawList("gui.overview-lore", Arrays.asList(
                        "&#94A3B8Running &#647F9C» &#A0B4C8{running}  &#94A3B8Stopped &#647F9C» &#94A3B8{stopped}  &#94A3B8Failed &#647F9C» &#E2E8F0{failed}",
                        "&#94A3B8Filter &#647F9C» &#E2E8F0{filter}  &#94A3B8Sort &#647F9C» &#E2E8F0{sort}",
                        "&#94A3B8Page &#E2E8F0{page}&#647F9C/&#E2E8F0{pages}"), tokens)))
                .build(), null);
    }

    private void drawModule(int slot, ModuleAdminService.Entry entry) {
        String[] tokens = {
                "{name}", entry.name,
                "{id}", entry.id,
                "{state}", StatusSubCommand.stateLabel(lang, entry.state),
                "{description}", entry.description,
                "{version}", entry.version,
                "{reason}", entry.failure == null ? "" : entry.failure
        };
        List<String> lore = new ArrayList<>(lang.rawList("gui.module-lore",
                Arrays.asList("&#94A3B8{description}", "&#94A3B8Version &#647F9C» &#E2E8F0{version}"), tokens));
        String actions = entry.required ? "gui.required-lore"
                : entry.state == ModuleAdminService.State.FAILED ? "gui.failed-lore" : "gui.toggle-lore";
        lore.addAll(lang.rawList(actions, Collections.emptyList(), tokens));

        Material icon = entry.required ? material(layout.requiredMaterial, Material.COMMAND_BLOCK)
                : entry.running() && layout.moduleIcons && entry.icon != null ? entry.icon
                : entry.state == ModuleAdminService.State.RUNNING ? material(layout.enabledMaterial, Material.LIGHT_BLUE_DYE)
                : entry.state == ModuleAdminService.State.FAILED ? material(layout.failedMaterial, Material.BARRIER)
                : material(layout.disabledMaterial, Material.GRAY_DYE);
        ItemBuilder item = new ItemBuilder(icon)
                .name(render(lang.raw("gui.module-name", "&#A0B4C8{name} &#647F9C» {state}", tokens)))
                .lore(renderList(lore))
                .flags(ItemFlag.HIDE_ENCHANTS, ItemFlag.HIDE_ATTRIBUTES);
        if (layout.enabledGlow && entry.running()) {
            item.enchant(Names.glow(), 1).flags(ItemFlag.HIDE_ENCHANTS);
        }
        setItem(slot, item.build(), event -> {
            if (!debounce()) {
                return;
            }
            if (event.getClick() == ClickType.RIGHT || event.getClick() == ClickType.SHIFT_RIGHT) {
                details.sendDetails(viewer, entry.id);
                return;
            }
            if (event.getClick() != ClickType.LEFT && event.getClick() != ClickType.SHIFT_LEFT) {
                return;
            }
            ModuleAdminService.Result result = administration.toggle(entry.id);
            feedback(result == ModuleAdminService.Result.CHANGED);
            if (result != ModuleAdminService.Result.CHANGED) {
                StatusSubCommand.sendResult(lang, viewer, result, entry.name, entry.running());
            }
            draw();
        });
    }

    private void drawFooter(int pages) {
        int base = (rows - 1) * SLOTS_PER_ROW;
        boolean pager = !(layout.hidePagerWhenSingle && pages <= 1);

        button(base + 1, layout.refreshMaterial, Material.PRISMARINE_CRYSTALS,
                lang.raw("gui.refresh-name", "&#A0B4C8Refresh"),
                lang.rawList("gui.refresh-lore", Collections.singletonList("&#94A3B8Read every module's state again.")),
                this::draw);
        button(base + 2, layout.filterMaterial, Material.HOPPER,
                lang.raw("gui.filter-name", "&#A0B4C8Filter &#647F9C» &#E2E8F0{filter}", "{filter}", filterLabel()),
                lang.rawList("gui.filter-lore", Collections.singletonList("&#A0B4C8Click &#647F9C» &#94A3B8All, Running, Stopped, Failed")),
                () -> {
                    state = state.nextFilter();
                    draw();
                });
        if (pager && state.page > 1) {
            button(base + 3, layout.previousMaterial, Material.ARROW,
                    lang.raw("gui.previous", "&#A0B4C8&lPrevious Page"), Collections.emptyList(), () -> {
                        state = state.previousPage();
                        draw();
                    });
        }
        button(base + 4, layout.closeMaterial, Material.BARRIER,
                lang.raw("gui.close", "&#E2E8F0&lClose"), Collections.emptyList(), viewer::closeInventory);
        if (pager && state.page < pages) {
            button(base + 5, layout.nextMaterial, Material.ARROW,
                    lang.raw("gui.next", "&#A0B4C8&lNext Page"), Collections.emptyList(), () -> {
                        state = state.nextPage();
                        draw();
                    });
        }
        button(base + 6, layout.sortMaterial, Material.COMPARATOR,
                lang.raw("gui.sort-name", "&#A0B4C8Sort &#647F9C» &#E2E8F0{sort}", "{sort}", sortLabel()),
                lang.rawList("gui.sort-lore", Collections.singletonList("&#A0B4C8Click &#647F9C» &#94A3B8Sort by state or name")),
                () -> {
                    state = state.toggleSort();
                    draw();
                });
        if (viewer.hasPermission(config.enableAllPermission)) {
            button(base + 7, layout.enableAllMaterial, Material.LIGHT_BLUE_WOOL,
                    lang.raw("gui.enable-all-name", "&#A0B4C8&lEnable All"),
                    lang.rawList("gui.enable-all-lore", Collections.singletonList("&#94A3B8Start every module that is off.")),
                    () -> bulk(true));
        }
        if (viewer.hasPermission(config.disableAllPermission)) {
            button(base + 8, layout.disableAllMaterial, Material.GRAY_WOOL,
                    lang.raw("gui.disable-all-name", "&#E2E8F0&lDisable All"),
                    lang.rawList("gui.disable-all-lore", Collections.singletonList("&#94A3B8Stop every optional module.")),
                    () -> bulk(false));
        }
    }

    private void bulk(boolean on) {
        if (!viewer.hasPermission(on ? config.enableAllPermission : config.disableAllPermission)) {
            feedback(false);
            return;
        }
        int changed = on ? administration.enableAll() : administration.disableAll();
        feedback(changed > 0);
        lang.send(viewer, on ? "modules.enabled-all" : "modules.disabled-all",
                on ? "&#A0B4C8&l✔ &#94A3B8Started &#E2E8F0{count} &#A0B4C8{count|module|modules}." : "&#A0B4C8&l✔ &#94A3B8Stopped &#E2E8F0{count} &#A0B4C8{count|module|modules}.",
                "{count}", String.valueOf(changed));
        draw();
    }

    private void button(int slot, String configured, Material fallback, String name, List<String> lore, Runnable action) {
        setControlButton(slot, material(configured, fallback), name, lore, event -> {
            if (debounce()) {
                action.run();
            }
        });
    }

    private String filterLabel() {
        String key = state.filter.key();
        return lang.raw("gui.filters." + key, capitalize(key));
    }

    private String sortLabel() {
        String key = state.sort.key();
        return lang.raw("gui.sorts." + key, capitalize(key));
    }

    private boolean debounce() {
        long now = System.nanoTime();
        if (!state.acceptsClick(now, CLICK_COOLDOWN_NANOS)) {
            return false;
        }
        state = state.clickedAt(now);
        return true;
    }

    private void feedback(boolean success) {
        String configured = success ? layout.successSound : layout.denySound;
        Sound sound = success ? Sound.UI_BUTTON_CLICK : Sound.ENTITY_VILLAGER_NO;
        if (configured != null && !configured.trim().isEmpty()) {
            try {
                sound = Names.soundOrThrow(configured.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
            }
        }
        viewer.playSound(viewer.getLocation(), sound, 1F, 1F);
    }

    private static Material material(String configured, Material fallback) {
        return safeMaterial(configured, fallback);
    }

    private static String capitalize(String key) {
        return key.isEmpty() ? key : Character.toUpperCase(key.charAt(0)) + key.substring(1);
    }
}
