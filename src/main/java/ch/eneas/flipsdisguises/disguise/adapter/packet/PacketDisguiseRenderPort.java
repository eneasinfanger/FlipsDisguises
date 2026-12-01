package ch.eneas.flipsdisguises.disguise.adapter.packet;

import ch.eneas.PluginMain;
import ch.eneas.flipsdisguises.disguise.adapter.packet.DisguiseRegistry.PlayerModel;
import ch.eneas.flipsdisguises.plugin.SyncTaskRunner;
import ch.eneas.flips.loader.api.Inject;
import ch.eneas.flips.loader.api.Injectable;
import ch.eneas.flipsdisguises.disguise.domain.MobDisguiseOptions;
import ch.eneas.flipsdisguises.disguise.domain.PlayerDisguiseOptions;
import ch.eneas.flipsdisguises.disguise.domain.SkinSnapshot;
import ch.eneas.flipsdisguises.disguise.domain.StoredDisguise;
import ch.eneas.flipsdisguises.disguise.port.DisguiseRenderPort;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListener;
import com.github.retrooper.packetevents.event.PacketListenerCommon;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.ConnectionState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.Optional;
import java.util.UUID;

/**
 * Shows entities as mobs or player models by rewriting packets per observer. The server-side entity is unchanged
 * (a real player keeps colliding, taking damage and so on); this class owns the attach/detach lifecycle and is the
 * packet listener facade, while the collaborators do the packet work.
 */
@Injectable
public final class PacketDisguiseRenderPort implements DisguiseRenderPort, PacketListener {

    private static final Logger LOG = LoggerFactory.getLogger(PacketDisguiseRenderPort.class);

    private final PluginMain plugin;
    private final SyncTaskRunner syncTasks;
    private final DisguiseRegistry registry;
    private final ViewerSync viewerSync;
    private final SelfDecoyManager decoys;
    private final EquipmentTracker equipment;
    private final PlayerModelPackets playerModels;
    private final SkinDisguiseAppearance appearance;
    private final OutboundPacketRewriter rewriter;
    private final AttackAnimations attacks;
    private volatile PacketListenerCommon packetHandle;

    @Inject
    public PacketDisguiseRenderPort(
        PluginMain plugin,
        SyncTaskRunner syncTasks,
        DisguiseRegistry registry,
        ViewerSync viewerSync,
        SelfDecoyManager decoys,
        EquipmentTracker equipment,
        PlayerModelPackets playerModels,
        SkinDisguiseAppearance appearance,
        OutboundPacketRewriter rewriter,
        AttackAnimations attacks
    ) {
        this.plugin = plugin;
        this.syncTasks = syncTasks;
        this.registry = registry;
        this.viewerSync = viewerSync;
        this.decoys = decoys;
        this.equipment = equipment;
        this.playerModels = playerModels;
        this.appearance = appearance;
        this.rewriter = rewriter;
        this.attacks = attacks;
    }

    public void registerPacketListener() {
        if (packetHandle != null) {
            return;
        }
        MobDisguisePacketTrace.configure(plugin);
        packetHandle = PacketEvents.getAPI().getEventManager().registerListener(this, PacketListenerPriority.NORMAL);
    }

    public void unregisterPacketListener() {
        if (packetHandle != null) {
            PacketEvents.getAPI().getEventManager().unregisterListener(packetHandle);
            packetHandle = null;
        }
    }

    @Override
    public boolean supportsMobType(EntityType type) {
        return MobDisguiseEntityMapping.isSupported(type);
    }

    @Override
    public boolean isMobDisguised(UUID entityUuid) {
        return registry.isDisguised(entityUuid);
    }

    @Override
    public Optional<StoredDisguise> mobDisguiseOf(UUID entityUuid) {
        EntityType type = registry.typeOf(entityUuid);
        if (type == null) {
            return Optional.empty();
        }
        PlayerModel model = registry.modelOf(entityUuid);
        if (model != null) {
            return Optional.of(StoredDisguise.player(model.skin(), model.shownName(), model.options(), null));
        }
        return Optional.of(StoredDisguise.mob(type, registry.optionsOf(entityUuid), null));
    }

    @Override
    public void attachPlayerModel(LivingEntity subject, SkinSnapshot skin, String shownName, PlayerDisguiseOptions options) {
        if (subject instanceof Player) {
            throw new IllegalArgumentException("A player model can only be attached to a non-player entity");
        }
        UUID sid = subject.getUniqueId();
        PlayerDisguiseOptions opts = options == null ? PlayerDisguiseOptions.DEFAULT : options;
        registry.put(sid, EntityType.PLAYER, MobDisguiseOptions.DEFAULT, new PlayerModel(skin, shownName, opts, PlayerModelPackets.profileNameOf(shownName, opts)));
        // PLAYER as the disguise type routes every spawn/metadata rewrite below through the player-model branches.
        viewerSync.syncEntityId(subject);
        equipment.refreshEquipmentPeFromBukkit(subject);
        viewerSync.refreshEntityTrackers(subject);
    }

    @Override
    public void attach(LivingEntity subject, EntityType type, MobDisguiseOptions options) {
        UUID sid = subject.getUniqueId();
        DisguiseRegistry.DisguiseState previous = registry.put(sid, type, options, null);
        PlayerModel replacedModel = previous == null ? null : previous.model();
        if (replacedModel != null) {
            syncTasks.runLater(() -> playerModels.removePlayerModelFromClients(sid, replacedModel), 5L);
        }
        viewerSync.syncEntityId(subject);
        if (plugin.getServer().isPrimaryThread()) {
            equipment.refreshEquipmentPeFromBukkit(subject);
        } else {
            syncTasks.runSync(() -> equipment.refreshEquipmentPeFromBukkit(subject));
        }
        viewerSync.refreshEntityTrackers(subject);
        if (subject instanceof Player) {
            syncTasks.runLater(() -> decoys.spawnSelfDecoy(subject), 3L);
        }
    }

    @Override
    public void detach(LivingEntity subject) {
        decoys.destroySelfDecoy(subject.getUniqueId());
        UUID sid = subject.getUniqueId();
        DisguiseRegistry.DisguiseState removed = registry.remove(sid);
        PlayerModel model = removed == null ? null : removed.model();
        viewerSync.refreshEntityTrackers(subject);
        if (model != null) {
            // Only after the tracker refresh has destroyed the client entity: dropping the profile earlier would
            // make the still-spawned player model fall back to the default skin for a moment.
            syncTasks.runLater(() -> playerModels.removePlayerModelFromClients(sid, model), 5L);
        }
    }

    @Override
    public void detachDecoyOnly(LivingEntity subject) {
        decoys.destroySelfDecoy(subject.getUniqueId());
        UUID sid = subject.getUniqueId();
        registry.remove(sid);
    }

    @Override
    public void detachDisconnected(UUID entityUuid) {
        decoys.destroySelfDecoy(entityUuid);
        DisguiseRegistry.DisguiseState removed = registry.remove(entityUuid);
        PlayerModel model = removed == null ? null : removed.model();
        if (model != null) {
            playerModels.removePlayerModelFromClients(entityUuid, model);
        }
    }

    @Override
    public void syncNewObserver(Player observer) {
        viewerSync.syncNewObserver(observer);
    }

    @Override
    public void setSpoofedPlayerName(UUID playerUuid, String spoofedName) {
        appearance.setSpoofedPlayerName(playerUuid, spoofedName);
    }

    @Override
    public void clearSpoofedPlayerName(UUID playerUuid) {
        appearance.clearSpoofedPlayerName(playerUuid);
    }

    @Override
    public void applyPlayerAppearance(Player player, PlayerDisguiseOptions options) {
        appearance.applyPlayerAppearance(player, options);
    }

    @Override
    public void clearPlayerAppearance(UUID playerUuid) {
        appearance.clearPlayerAppearance(playerUuid);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getConnectionState() != ConnectionState.PLAY) {
            return;
        }
        MobDisguisePacketTrace.logClientInbound(LOG, plugin, event, "");
        decoys.swallowSelfDecoyInteraction(event);
        decoys.mirrorSelfDecoyOnMovement(event);
        attacks.onSubjectSwing(event);
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        rewriter.onPacketSend(event);
    }
}
