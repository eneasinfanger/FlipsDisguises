package ch.eneas;

import ch.eneas.flips.loader.api.FlipsLoader;
import ch.eneas.flips.loader.api.FlipsLoaderConfig.DebugCategory;
import ch.eneas.flips.loader.api.Injectable;
import ch.eneas.flipsdisguises.compat.ServerVersions;
import com.github.retrooper.packetevents.PacketEvents;
import io.github.retrooper.packetevents.factory.spigot.SpigotPacketEventsBuilder;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.logging.Level;

/**
 * Plugin entry point. It is {@link Injectable} so the services that need the plugin (scheduling, config, listener
 * registration) can have it injected like any other collaborator.
 */
@Injectable
public class PluginMain extends JavaPlugin {
    private static final String SHADED_PACKAGE = "ch.eneas.flipsdisguises.shaded";
    private volatile boolean loaderStarted;

    @Override
    public void onEnable() {
        if (!ServerVersions.isSupported()) {
            getLogger().severe("FlipsDisguises needs Minecraft " + ServerVersions.MINIMUM + " or newer, but this server runs "
                + ServerVersions.current() + ". Disabling plugin.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        saveDefaultConfig();
        reloadConfig();
        // PacketEvents must be initialized before any PacketEvents-dependent @Injectable is constructed.
        if (!startPacketEvents()) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        startLoader();
    }

    @Override
    public void onDisable() {
        stopLoader();
        stopPacketEvents();
    }

    private boolean startPacketEvents() {
        try {
            var api = SpigotPacketEventsBuilder.build(this);
            PacketEvents.setAPI(api);
            api.getSettings().checkForUpdates(false);
            api.load();
            api.init();
            return true;
        } catch (Exception ex) {
            getLogger().log(Level.SEVERE, "PacketEvents failed to start; disabling plugin.", ex);
            stopPacketEvents();
            return false;
        }
    }

    private void stopPacketEvents() {
        try {
            if (PacketEvents.getAPI() != null) {
                PacketEvents.getAPI().terminate();
            }
        } catch (Exception ex) {
            getSLF4JLogger().error("Failed to terminate PacketEvents API:", ex);
        }
    }

    private void startLoader() {
        int traceLvl = getConfig().getInt("trace-level", 0);
        FlipsLoader.getLoader().initPluginClasses(this, c -> {
            c.ignoredPackages(List.of(SHADED_PACKAGE));
            if (traceLvl >= 1) {
                c.debugLoader(DebugCategory.INITIALIZATION);
            }
            if (traceLvl >= 2) {
                c.debugLoader(DebugCategory.CLASS_LOADING, DebugCategory.INJECTION);
            }
        });
        loaderStarted = true;
    }

    private void stopLoader() {
        if (!loaderStarted) {
            return;
        }
        try {
            FlipsLoader.deinitPlugin(this);
        } catch (Exception e) {
            getSLF4JLogger().error("Failed to deinitialize FlipsLoader:", e);
        }
        loaderStarted = false;
    }
}
