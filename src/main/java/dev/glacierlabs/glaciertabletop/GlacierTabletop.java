package dev.glacierlabs.glaciertabletop;

import dev.glacierlabs.glaciertabletop.runtime.GlacierTabletopRuntime;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.logging.Level;

public final class GlacierTabletop extends JavaPlugin {
    private GlacierTabletopRuntime runtime;

    @Override
    public void onEnable() {
        runtime = new GlacierTabletopRuntime(this);
        try {
            runtime.start();
        } catch (Throwable t) {
            getLogger().log(Level.SEVERE, "Error during GlacierTabletop startup", t);
            getServer().getPluginManager().disablePlugin(this);
        }
    }

    @Override
    public void onDisable() {
        if (runtime != null) {
            runtime.stop();
            runtime = null;
        }
        getLogger().info("GlacierTabletop has been disabled.");
    }
}
