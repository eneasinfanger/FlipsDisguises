package ch.eneas.flipsdisguises.plugin;

import ch.eneas.PluginMain;
import ch.eneas.flips.loader.api.Inject;
import ch.eneas.flips.loader.api.Injectable;
import ch.eneas.flips.loader.api.Service;
import ch.eneas.flipsdisguises.api.FlipsDisguisesApi;
import org.bukkit.plugin.ServicePriority;

@Injectable
public final class ApiRegistrationService implements Service {

    private final PluginMain plugin;
    private final FlipsDisguisesApi api;

    @Inject
    public ApiRegistrationService(PluginMain plugin, FlipsDisguisesApi api) {
        this.plugin = plugin;
        this.api = api;
    }

    @Override
    public void startup() {
        plugin.getServer().getServicesManager().register(FlipsDisguisesApi.class, api, plugin, ServicePriority.Normal);
    }

    @Override
    public void shutdown() {
        plugin.getServer().getServicesManager().unregisterAll(plugin);
    }
}
