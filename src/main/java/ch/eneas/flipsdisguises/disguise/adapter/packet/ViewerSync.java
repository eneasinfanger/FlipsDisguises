package ch.eneas.flipsdisguises.disguise.adapter.packet;

import ch.eneas.PluginMain;
import ch.eneas.flipsdisguises.plugin.SyncTaskRunner;
import ch.eneas.flips.loader.api.Inject;
import ch.eneas.flips.loader.api.Injectable;
import ch.eneas.flipsdisguises.disguise.domain.MobDisguiseOptions;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.player.EquipmentSlot;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityEquipment;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDestroyEntities;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Re-sends disguised entities to the players who watch them, after the disguise or the viewer changes. */
@Injectable
public final class ViewerSync {

    private final PluginMain plugin;
    private final SyncTaskRunner syncTasks;
    private final DisguiseRegistry registry;
    private final EquipmentTracker equipment;
    private final PlayerModelPackets playerModels;
    private final DisguisePackets packets;

    @Inject
    public ViewerSync(
        PluginMain plugin,
        SyncTaskRunner syncTasks,
        DisguiseRegistry registry,
        EquipmentTracker equipment,
        PlayerModelPackets playerModels,
        DisguisePackets packets
    ) {
        this.plugin = plugin;
        this.syncTasks = syncTasks;
        this.registry = registry;
        this.equipment = equipment;
        this.playerModels = playerModels;
        this.packets = packets;
    }

    public void syncNewObserver(Player observer) {
        syncTasks.runLater(() -> {
            if (!observer.isOnline()) {
                return;
            }
            List<Player> toRefresh = new ArrayList<>();
            for (Player disguised : plugin.getServer().getOnlinePlayers()) {
                if (!registry.isDisguised(disguised.getUniqueId())) {
                    continue;
                }
                if (disguised.getUniqueId().equals(observer.getUniqueId())) {
                    continue;
                }
                if (disguised.getWorld() != observer.getWorld()) {
                    continue;
                }
                if (!disguised.isValid()) {
                    continue;
                }
                toRefresh.add(disguised);
            }
            syncTasks.runLater(() -> {
                if (!observer.isOnline()) {
                    return;
                }
                for (Player disguised : toRefresh) {
                    if (!disguised.isValid()) {
                        continue;
                    }
                    EntityType bukkitMob = registry.typeOf(disguised.getUniqueId());
                    if (bukkitMob == null) {
                        continue;
                    }
                    MobDisguiseOptions opts = registry.optionsOf(disguised.getUniqueId());
                    sendExplicitMobDisguiseSpawn(observer, disguised, disguised.getEntityId(), bukkitMob, opts);
                }
            }, 2L);
        }, 1L);
    }

    /**
     * A player that respawns, changes world or teleports far away starts tracking disguised players it has never
     * seen. The vanilla spawn for those can be lost while the client is still switching levels or loading chunks,
     * leaving the disguised player invisible. Once the observer has settled, re-send the disguise to every
     * disguised player the server says it is now tracking. Two passes cover slow chunk loading.
     */
    void scheduleObserverHeal(UUID observerUuid) {
        for (long delay : new long[] {15L, 50L}) {
            syncTasks.runLater(() -> healObserver(observerUuid), delay);
        }
    }

    void healObserver(UUID observerUuid) {
        Player observer = plugin.getServer().getPlayer(observerUuid);
        if (observer == null || !observer.isOnline()) {
            return;
        }
        // Every disguised entity, players and plain mobs alike: a mob restored on chunk load is disguised while
        // a joining observer's client is still loading, so its re-spawn is the packet most likely to be lost.
        for (Map.Entry<UUID, DisguiseRegistry.DisguiseState> entry : registry.states().entrySet()) {
            UUID sid = entry.getKey();
            if (sid.equals(observerUuid)) {
                continue;
            }
            Entity entity = plugin.getServer().getEntity(sid);
            if (!(entity instanceof LivingEntity disguised)
                || !disguised.isValid()
                || disguised.getWorld() != observer.getWorld()
                || !disguised.getTrackedBy().contains(observer)) {
                continue;
            }
            sendExplicitMobDisguiseSpawn(
                observer,
                disguised,
                disguised.getEntityId(),
                entry.getValue().type(),
                registry.optionsOf(sid)
            );
        }
    }

    void syncEntityId(LivingEntity entity) {
        UUID sid = entity.getUniqueId();
        if (!registry.isDisguised(sid)) {
            return;
        }
        registry.bindEntityId(sid, entity.getEntityId());
    }

    void refreshEntityTrackers(LivingEntity subject) {
        syncTasks.runLater(() -> {
            if (!subject.isValid()) {
                return;
            }
            equipment.refreshEquipmentPeFromBukkit(subject);
            int eid = subject.getEntityId();
            for (Player viewer : subject.getWorld().getPlayers()) {
                if (viewer.getUniqueId().equals(subject.getUniqueId())) {
                    continue;
                }
                PacketEvents.getAPI().getPlayerManager().sendPacketSilently(viewer, new WrapperPlayServerDestroyEntities(eid));
            }
            syncTasks.runLater(() -> resendMobDisguiseToOtherViewers(subject), 2L);
        }, 1L);
    }

    /**
     * Destroys the client entity, waits, then forces a full
     * resync so rewritten spawn/metadata packets are observed (hide/show retriggers tracker pipeline on Paper).
     * Additionally sends the mob spawn replacement, metadata and equipment explicitly, because relying on the
     * re-track pipeline alone can leave viewers with no entity at all (player/entity vanishes completely).
     */
    void resendMobDisguiseToOtherViewers(LivingEntity subject) {
        if (!subject.isValid()) {
            return;
        }
        UUID sid = subject.getUniqueId();
        EntityType bukkitMob = registry.typeOf(sid);
        if (bukkitMob == null) {
            for (Player viewer : subject.getWorld().getPlayers()) {
                if (!viewer.getUniqueId().equals(sid)) {
                    viewer.hideEntity(plugin, subject);
                    viewer.showEntity(plugin, subject);
                }
            }
            return;
        }
        MobDisguiseOptions opts = registry.optionsOf(sid);
        int eid = subject.getEntityId();
        for (Player viewer : subject.getWorld().getPlayers()) {
            if (viewer.getUniqueId().equals(subject.getUniqueId())) {
                continue;
            }
            sendExplicitMobDisguiseSpawn(viewer, subject, eid, bukkitMob, opts);
        }
    }

    /**
     * Deterministic disguise delivery: destroy the real client-side entity, then send the mob spawn, metadata and
     * equipment packets directly. Guarantees viewers see the disguise even if the tracker respawn is lost or
     * rewritten inconsistently (fixes players/entities vanishing for all observers). No hide/show: the tracker
     * keeps streaming movement/metadata for the real entity id, which the packet listener rewrites to the mob.
     */
    void sendExplicitMobDisguiseSpawn(
        Player viewer,
        LivingEntity subject,
        int eid,
        EntityType bukkitMob,
        MobDisguiseOptions opts
    ) {
        User user = PacketEvents.getAPI().getPlayerManager().getUser(viewer);
        if (user == null) {
            return;
        }
        Vector3d pos = new Vector3d(subject.getX(), subject.getY(), subject.getZ());
        PacketWrapper<?> spawn = DisguisePackets.buildMobSpawnReplacement(
            eid,
            subject.getUniqueId(),
            pos,
            subject.getYaw(),
            subject.getPitch(),
            bukkitMob,
            opts
        );
        spawn.setServerVersion(PacketEvents.getAPI().getServerManager().getVersion());
        spawn.setClientVersion(user.getClientVersion());

        ClientVersion cv = user.getClientVersion();
        WrapperPlayServerEntityMetadata metadata = new WrapperPlayServerEntityMetadata(
            eid,
            new ArrayList<>(packets.disguiseMetadata(cv, subject.getUniqueId(), bukkitMob, opts))
        );

        PacketEvents.getAPI().getPlayerManager().sendPacketSilently(viewer, new WrapperPlayServerDestroyEntities(eid));
        for (PacketWrapper<?> prelude : playerModels.playerModelPrelude(subject.getUniqueId())) {
            DisguisePackets.stamp(prelude, spawn.getServerVersion(), cv);
            PacketEvents.getAPI().getPlayerManager().sendPacketSilently(viewer, prelude);
        }
        PacketEvents.getAPI().getPlayerManager().sendPacketSilently(viewer, spawn);
        PacketEvents.getAPI().getPlayerManager().sendPacketSilently(viewer, metadata);
        for (PacketWrapper<?> postlude : playerModels.playerModelPostlude(subject.getUniqueId(), eid)) {
            DisguisePackets.stamp(postlude, spawn.getServerVersion(), cv);
            PacketEvents.getAPI().getPlayerManager().sendPacketSilently(viewer, postlude);
        }

        Map<EquipmentSlot, ItemStack> slots = registry.equipmentOf(subject.getUniqueId());
        if (slots != null && !slots.isEmpty()) {
            WrapperPlayServerEntityEquipment equipment = new WrapperPlayServerEntityEquipment(
                eid,
                EquipmentTracker.toOrderedEquipmentList(slots)
            );
            PacketEvents.getAPI().getPlayerManager().sendPacketSilently(viewer, equipment);
        }
    }

}
