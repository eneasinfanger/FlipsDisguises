package ch.eneas.flipsdisguises.disguise.adapter.packet;

import ch.eneas.PluginMain;
import ch.eneas.flipsdisguises.plugin.SyncTaskRunner;
import ch.eneas.flips.loader.api.Inject;
import ch.eneas.flips.loader.api.Injectable;
import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import io.papermc.paper.event.player.PlayerTrackEntityEvent;
import ch.eneas.flipsdisguises.compat.OptionalEvents;
import org.bukkit.event.entity.EntityEvent;
import org.bukkit.event.player.PlayerEvent;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

import java.util.UUID;

/** Bukkit events that keep packet disguises correct across respawns, world changes, teleports and equipment changes. */
@Injectable
public final class DisguiseEventListener implements Listener {

    private final PluginMain plugin;
    private final SyncTaskRunner syncTasks;
    private final DisguiseRegistry registry;
    private final ViewerSync viewerSync;
    private final SelfDecoyManager decoys;
    private final EquipmentTracker equipment;
    private final DisguiseSounds sounds;
    private final AttackAnimations attacks;
    private final SkinDisguiseAppearance appearance;
    private final PacketDisguiseRenderPort port;

    @Inject
    public DisguiseEventListener(
        PluginMain plugin,
        SyncTaskRunner syncTasks,
        DisguiseRegistry registry,
        ViewerSync viewerSync,
        SelfDecoyManager decoys,
        EquipmentTracker equipment,
        DisguiseSounds sounds,
        AttackAnimations attacks,
        SkinDisguiseAppearance appearance,
        PacketDisguiseRenderPort port
    ) {
        this.plugin = plugin;
        this.syncTasks = syncTasks;
        this.registry = registry;
        this.viewerSync = viewerSync;
        this.decoys = decoys;
        this.equipment = equipment;
        this.sounds = sounds;
        this.attacks = attacks;
        this.appearance = appearance;
        this.port = port;
    }

    /** Events that only newer servers have; older ones get a fallback instead of a failing listener. */
    public void registerOptionalEvents() {
        // Disguises sent while the joining client was still on the loading screen may have been dropped.
        OptionalEvents.register(plugin, "io.papermc.paper.event.player.PlayerClientLoadedWorldEvent",
            EventPriority.MONITOR, false, e -> {
                if (e instanceof PlayerEvent pe) {
                    viewerSync.scheduleObserverHeal(pe.getPlayer().getUniqueId());
                }
            });
        boolean hasEquipmentEvent = OptionalEvents.register(plugin, "io.papermc.paper.event.entity.EntityEquipmentChangedEvent",
            EventPriority.MONITOR, true, e -> {
                if (e instanceof EntityEvent ee && ee.getEntity() instanceof LivingEntity le) {
                    equipment.onEquipmentChanged(le);
                }
            });
        if (!hasEquipmentEvent) {
            equipment.startPolling();
        }
    }

    /** A viewer that starts tracking a skinned player (join, range, respawn) gets the appearance after the spawn. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTrackPlayer(PlayerTrackEntityEvent event) {
        if (!(event.getEntity() instanceof Player subject) || !registry.hasAppearance(subject.getUniqueId())) {
            return;
        }
        Player observer = event.getPlayer();
        syncTasks.runLater(() -> appearance.sendPlayerAppearance(subject, observer), 3L);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onRespawn(PlayerRespawnEvent event) {
        UUID sid = event.getPlayer().getUniqueId();
        viewerSync.scheduleObserverHeal(sid);
        appearance.rekeyPlayerAppearance(event.getPlayer());
        if (!registry.isDisguised(sid)) {
            return;
        }
        // The respawned player is a new entity with a new id. Re-key immediately so spawn packets sent to
        // observers before the next tick are already rewritten, instead of briefly showing a real player.
        viewerSync.syncEntityId(event.getPlayer());
        syncTasks.runSync(() -> {
            Player p = plugin.getServer().getPlayer(sid);
            if (p != null && registry.isDisguised(sid)) {
                viewerSync.syncEntityId(p);
                equipment.refreshEquipmentPeFromBukkit(p);
                viewerSync.refreshEntityTrackers(p);
                // The client rebuilds its world on respawn; a decoy sent before that finishes is lost.
                syncTasks.runLater(() -> {
                    Player again = plugin.getServer().getPlayer(sid);
                    if (again != null) {
                        decoys.spawnSelfDecoy(again);
                    }
                }, 3L);
            }
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onObserverTeleport(PlayerTeleportEvent event) {
        viewerSync.scheduleObserverHeal(event.getPlayer().getUniqueId());
    }

    /** The client discards the decoy together with its world; drop the server-side record so it is rebuilt on respawn. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        Player p = event.getEntity();
        if (registry.isDisguised(p.getUniqueId())) {
            decoys.destroySelfDecoy(p.getUniqueId());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityRemoveFromWorld(EntityRemoveFromWorldEvent event) {
        Entity e = event.getEntity();
        if (e instanceof LivingEntity && !(e instanceof Player)) {
            port.detachDisconnected(e.getUniqueId());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerChangedWorld(PlayerChangedWorldEvent event) {
        Player p = event.getPlayer();
        viewerSync.scheduleObserverHeal(p.getUniqueId());
        if (registry.isDisguised(p.getUniqueId())) {
            syncTasks.runSync(() -> {
                viewerSync.syncEntityId(p);
                equipment.refreshEquipmentPeFromBukkit(p);
                viewerSync.refreshEntityTrackers(p);
                syncTasks.runLater(() -> decoys.spawnSelfDecoy(p), 3L);
            });
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamageRefreshSoundAnchor(EntityDamageEvent event) {
        sounds.refreshAnchor(event.getEntity());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onItemHeld(PlayerItemHeldEvent event) {
        equipment.onHeldSlotChanged(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDropItem(PlayerDropItemEvent event) {
        attacks.onDropItem(event.getPlayer());
    }
}
