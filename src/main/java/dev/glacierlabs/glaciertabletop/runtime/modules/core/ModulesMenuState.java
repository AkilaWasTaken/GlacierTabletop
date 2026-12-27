package dev.glacierlabs.glaciertabletop.runtime.modules.core;

import dev.glacierlabs.glaciertabletop.runtime.util.gui.AbstractFramedMenu;

import java.util.Locale;

final class ModulesMenuState {
    enum Filter {
        ALL,
        RUNNING,
        STOPPED,
        FAILED;

        boolean includes(ModuleAdminService.Entry entry) {
            switch (this) {
                case RUNNING:
                    return entry.state == ModuleAdminService.State.RUNNING;
                case STOPPED:
                    return entry.state == ModuleAdminService.State.STOPPED;
                case FAILED:
                    return entry.state == ModuleAdminService.State.FAILED;
                default:
                    return true;
            }
        }

        String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        private Filter next() {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    enum Sort {
        STATE,
        NAME;

        String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    final Filter filter;
    final Sort sort;
    final int page;
    private final long lastClick;

    private ModulesMenuState(Filter filter, Sort sort, int page, long lastClick) {
        this.filter = filter;
        this.sort = sort;
        this.page = Math.max(1, page);
        this.lastClick = lastClick;
    }

    static ModulesMenuState initial() {
        return new ModulesMenuState(Filter.ALL, Sort.STATE, 1, 0L);
    }

    boolean acceptsClick(long now, long cooldown) {
        return AbstractFramedMenu.acceptsClick(lastClick, now, cooldown);
    }

    ModulesMenuState clickedAt(long now) {
        return new ModulesMenuState(filter, sort, page, now);
    }

    ModulesMenuState clampPage(int totalPages) {
        int clamped = Math.min(page, Math.max(1, totalPages));
        return clamped == page ? this : new ModulesMenuState(filter, sort, clamped, lastClick);
    }

    ModulesMenuState previousPage() {
        return new ModulesMenuState(filter, sort, page - 1, lastClick);
    }

    ModulesMenuState nextPage() {
        return new ModulesMenuState(filter, sort, page + 1, lastClick);
    }

    ModulesMenuState nextFilter() {
        return new ModulesMenuState(filter.next(), sort, 1, lastClick);
    }

    ModulesMenuState toggleSort() {
        return new ModulesMenuState(filter, sort == Sort.STATE ? Sort.NAME : Sort.STATE, 1, lastClick);
    }
}
