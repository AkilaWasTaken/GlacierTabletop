/**
 * The supported integration surface for GlacierTabletop.
 *
 * <h2>Getting the API</h2>
 * <p>Declare GlacierTabletop as a dependency and resolve its Bukkit service
 * from your plugin's {@code onEnable}:</p>
 *
 * <pre>{@code
 * GlacierTabletopApi tabletop = GlacierTabletopProvider.get();
 * tabletop.getTabletopApi().ifPresent(api ->
 *         api.getStats(player.getUniqueId(), ModuleIds.CHESS));
 * }</pre>
 *
 * <p>The API is included in the normal GlacierTabletop JAR. Use that JAR as a
 * {@code provided} dependency and do not shade these classes.</p>
 *
 * <h2>Optional integrations</h2>
 * <p>When GlacierTabletop itself is optional, keep every GlacierTabletop reference in a
 * separate integration class. Check {@code PluginManager#getPlugin("GlacierTabletop")}
 * from your main plugin first, and only load that class when GlacierTabletop is
 * present. Calling {@link dev.glacierlabs.glaciertabletop.api.GlacierTabletopProvider#getIfPresent()}
 * cannot protect code whose GlacierTabletop types are already being linked.</p>
 *
 * <h2>Usage</h2>
 * <ul>
 *   <li>Call service and feature methods on the Bukkit primary thread.</li>
 *   <li>Check feature availability because modules can be disabled at runtime.</li>
 *   <li>Treat module information, game info and stats as immutable.</li>
 * </ul>
 *
 * <p>Only this package and its subpackages are covered by the compatibility
 * policy. Everything else is an implementation detail.</p>
 *
 * @since 1.0.0
 */
package dev.glacierlabs.glaciertabletop.api;
