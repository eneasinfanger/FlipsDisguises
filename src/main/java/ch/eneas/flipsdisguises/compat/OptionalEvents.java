package ch.eneas.flipsdisguises.compat;

import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;

import java.util.function.Consumer;

/**
 * Registers a handler for an event that only exists on some server versions.
 *
 * <p>A normal {@code @EventHandler} method naming a missing event class makes the whole listener fail to register
 * with a {@link NoClassDefFoundError}. Looking the class up by name keeps that class out of every signature this
 * plugin loads, so on an older server the handler is simply not registered.
 */
public final class OptionalEvents {

    private static final Listener TOKEN = new Listener() {
    };

    private OptionalEvents() {
    }

    /**
     * @param handler receives the event; cast it to a stable supertype ({@code PlayerEvent}, {@code EntityEvent}, ...)
     * @return {@code true} if the event exists on this server and the handler was registered
     */
    public static boolean register(
        Plugin plugin,
        String eventClassName,
        EventPriority priority,
        boolean ignoreCancelled,
        Consumer<Event> handler
    ) {
        Class<? extends Event> type;
        try {
            type = Class.forName(eventClassName).asSubclass(Event.class);
        } catch (ClassNotFoundException | LinkageError | ClassCastException e) {
            return false;
        }
        plugin.getServer().getPluginManager().registerEvent(
            type, TOKEN, priority, (listener, event) -> handler.accept(event), plugin, ignoreCancelled
        );
        return true;
    }
}
