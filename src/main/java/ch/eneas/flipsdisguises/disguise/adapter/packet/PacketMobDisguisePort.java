package ch.eneas.flipsdisguises.disguise.adapter.packet;

import ch.eneas.PluginMain;
import ch.eneas.flips.loader.api.Inject;
import ch.eneas.flips.loader.api.Injectable;
import ch.eneas.flipsdisguises.disguise.domain.MobDisguiseOptions;
import ch.eneas.flipsdisguises.disguise.domain.PlayerDisguiseOptions;
import ch.eneas.flipsdisguises.disguise.domain.SkinProperty;
import ch.eneas.flipsdisguises.disguise.domain.SkinSnapshot;
import ch.eneas.flipsdisguises.disguise.domain.StoredDisguise;
import ch.eneas.flipsdisguises.disguise.port.MobDisguisePort;
import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.exception.PacketProcessException;
import com.github.retrooper.packetevents.netty.buffer.ByteBufHelper;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.util.Vector3i;
import com.github.retrooper.packetevents.event.PacketListener;
import com.github.retrooper.packetevents.event.PacketListenerCommon;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.ConnectionState;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.protocol.player.UserProfile;
import com.github.retrooper.packetevents.protocol.player.GameMode;
import com.github.retrooper.packetevents.protocol.player.TextureProperty;
import com.github.retrooper.packetevents.protocol.attribute.Attributes;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoRemove;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerUpdateAttributes;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import com.github.retrooper.packetevents.protocol.entity.EntityPositionData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.protocol.sound.Sound;
import com.github.retrooper.packetevents.protocol.sound.SoundCategory;
import com.github.retrooper.packetevents.protocol.sound.StaticSound;
import com.github.retrooper.packetevents.resources.ResourceLocation;
import com.github.retrooper.packetevents.protocol.player.Equipment;
import com.github.retrooper.packetevents.protocol.player.EquipmentSlot;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerTeams;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityEquipment;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityHeadLook;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityPositionSync;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityRelativeMoveAndRotation;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityRotation;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntitySoundEffect;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSoundEffect;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityTeleport;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDestroyEntities;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfo;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoUpdate;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnLivingEntity;
import com.github.retrooper.packetevents.util.EventCreationUtil;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnPlayer;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerTeams;
import com.github.retrooper.packetevents.protocol.player.InteractionHand;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientAnimation;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityAnimation;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityStatus;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerPosition;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerPositionAndRotation;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerRotation;
import io.papermc.paper.event.player.PlayerTrackEntityEvent;
import ch.eneas.flipsdisguises.compat.OptionalEvents;
import org.bukkit.event.entity.EntityEvent;
import org.bukkit.event.player.PlayerEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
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
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

@Injectable
public final class PacketMobDisguisePort implements MobDisguisePort, PacketListener, Listener {

    private static final Logger LOG = LoggerFactory.getLogger(PacketMobDisguisePort.class);

    private final PluginMain plugin;
    private final Map<UUID, EntityType> mobTypeByEntityUuid = new ConcurrentHashMap<>();
    private final Map<UUID, MobDisguiseOptions> mobOptionsByEntityUuid = new ConcurrentHashMap<>();
    private final Map<Integer, UUID> disguisedEntityIds = new ConcurrentHashMap<>();
    /**
     * Entities shown as a player model. These are also in {@link #mobTypeByEntityUuid} with the type
     * {@link EntityType#PLAYER}. The player-info profile uses the entity's own UUID, which is what ties the spawned
     * player entity to its skin on the client.
     */
    private final Map<UUID, PlayerModel> playerModelByEntityUuid = new ConcurrentHashMap<>();
    /**
     * Appearance options of real players wearing a skin disguise, and the entity id they currently have, so server
     * metadata updates for them can be patched in flight without turning them into a rewritten entity.
     */
    private final Map<UUID, PlayerDisguiseOptions> appearanceByPlayerUuid = new ConcurrentHashMap<>();
    private final Map<Integer, UUID> appearanceEntityIds = new ConcurrentHashMap<>();
    /** Player-disguise name spoofing for player-info packets (tab list + overhead nameplate). */
    private final Map<UUID, String> spoofedNameByPlayerUuid = new ConcurrentHashMap<>();
    /**
     * Client-side-only decoy mob per disguised player so the subject sees their own disguise in third person.
     * The decoy is never sent to other viewers and never registered in {@link #disguisedEntityIds}, so
     * behaviour for everyone else is unchanged. Ids are chosen far above the server's entity id counter.
     */
    private final Map<UUID, Integer> decoyIdBySubjectUuid = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> decoyUuidBySubjectUuid = new ConcurrentHashMap<>();
    /**
     * Last-known PE items per equipment slot. Outgoing {@code ENTITY_EQUIPMENT} is often a delta; merging it fixes
     * wrong hands (stale Bukkit snapshots) and matches the server's authoritative item stacks.
     */
    private final Map<UUID, EnumMap<EquipmentSlot, ItemStack>> equipmentPeByEntityUuid = new ConcurrentHashMap<>();

    private static final List<EquipmentSlot> EQUIPMENT_WRITE_ORDER = List.of(
        EquipmentSlot.MAIN_HAND,
        EquipmentSlot.OFF_HAND,
        EquipmentSlot.BOOTS,
        EquipmentSlot.LEGGINGS,
        EquipmentSlot.CHEST_PLATE,
        EquipmentSlot.HELMET
    );
    private volatile PacketListenerCommon packetHandle;

    /** Entity status that starts the melee attack animation of mobs whose arms/head are not driven by the swing packet. */
    private static final int ATTACK_ANIMATION_STATUS = 4;
    private static final int GOAT_LOWER_HEAD_STATUS = 58;
    private static final int GOAT_RAISE_HEAD_STATUS = 59;
    /**
     * Attack poses that are metadata values rather than animations: polar bear standing (17), ghast charging (16),
     * blaze on-fire flag (16) and vex charging flag (16).
     */
    private static final Map<EntityType, MetadataPose> METADATA_ATTACK_POSES = Map.of(
        EntityType.POLAR_BEAR, new MetadataPose(
            new EntityData<>(17, EntityDataTypes.BOOLEAN, true), new EntityData<>(17, EntityDataTypes.BOOLEAN, false)
        ),
        EntityType.GHAST, new MetadataPose(
            new EntityData<>(16, EntityDataTypes.BOOLEAN, true), new EntityData<>(16, EntityDataTypes.BOOLEAN, false)
        ),
        EntityType.BLAZE, new MetadataPose(
            new EntityData<>(16, EntityDataTypes.BYTE, (byte) 1), new EntityData<>(16, EntityDataTypes.BYTE, (byte) 0)
        ),
        EntityType.VEX, new MetadataPose(
            new EntityData<>(16, EntityDataTypes.BYTE, (byte) 1), new EntityData<>(16, EntityDataTypes.BYTE, (byte) 0)
        )
    );
    /** Sound played on each swing; keys missing from the sound registry are skipped at send time. */
    private static final Map<EntityType, AttackSound> ATTACK_SOUNDS = Map.ofEntries(
        attackSound(EntityType.IRON_GOLEM, "entity.iron_golem.attack", SoundCategory.NEUTRAL),
        attackSound(EntityType.RAVAGER, "entity.ravager.attack", SoundCategory.HOSTILE),
        attackSound(EntityType.HOGLIN, "entity.hoglin.attack", SoundCategory.HOSTILE),
        attackSound(EntityType.ZOGLIN, "entity.zoglin.attack", SoundCategory.HOSTILE),
        attackSound(EntityType.WARDEN, "entity.warden.attack_impact", SoundCategory.HOSTILE),
        attackSound(EntityType.GOAT, "entity.goat.ram_impact", SoundCategory.NEUTRAL),
        attackSound(EntityType.POLAR_BEAR, "entity.polar_bear.warning", SoundCategory.NEUTRAL),
        attackSound(EntityType.GHAST, "entity.ghast.shoot", SoundCategory.HOSTILE),
        attackSound(EntityType.VEX, "entity.vex.charge", SoundCategory.HOSTILE),
        attackSound(EntityType.PHANTOM, "entity.phantom.bite", SoundCategory.HOSTILE),
        attackSound(EntityType.SLIME, "entity.slime.attack", SoundCategory.HOSTILE),
        attackSound(EntityType.GUARDIAN, "entity.guardian.attack", SoundCategory.HOSTILE),
        attackSound(EntityType.BEE, "entity.bee.sting", SoundCategory.NEUTRAL),
        attackSound(EntityType.DOLPHIN, "entity.dolphin.attack", SoundCategory.NEUTRAL),
        attackSound(EntityType.FOX, "entity.fox.bite", SoundCategory.NEUTRAL),
        attackSound(EntityType.PANDA, "entity.panda.bite", SoundCategory.NEUTRAL),
        attackSound(EntityType.FROG, "entity.frog.tongue", SoundCategory.NEUTRAL)
    );

    /** Throw/shoot sounds played when the disguised player drops an item (not on every swing). */
    private static final Map<EntityType, AttackSound> THROW_SOUNDS = Map.ofEntries(
        attackSound(EntityType.BLAZE, "entity.blaze.shoot", SoundCategory.HOSTILE),
        attackSound(EntityType.SKELETON, "entity.skeleton.shoot", SoundCategory.HOSTILE),
        attackSound(EntityType.STRAY, "entity.stray.shoot", SoundCategory.HOSTILE),
        attackSound(EntityType.BOGGED, "entity.bogged.shoot", SoundCategory.HOSTILE),
        attackSound(EntityType.DROWNED, "entity.drowned.shoot", SoundCategory.HOSTILE),
        attackSound(EntityType.WITCH, "entity.witch.throw", SoundCategory.HOSTILE),
        attackSound(EntityType.SHULKER, "entity.shulker.shoot", SoundCategory.HOSTILE),
        attackSound(EntityType.WITHER, "entity.wither.shoot", SoundCategory.HOSTILE),
        attackSound(EntityType.BREEZE, "entity.breeze.shoot", SoundCategory.HOSTILE),
        attackSound(EntityType.SNOW_GOLEM, "entity.snow_golem.shoot", SoundCategory.NEUTRAL),
        attackSound(EntityType.LLAMA, "entity.llama.spit", SoundCategory.NEUTRAL),
        attackSound(EntityType.TRADER_LLAMA, "entity.llama.spit", SoundCategory.NEUTRAL)
    );

    private static Map.Entry<EntityType, AttackSound> attackSound(EntityType type, String key, SoundCategory category) {
        return Map.entry(type, new AttackSound(key, category));
    }
    private static final double ATTACK_SOUND_RANGE_SQ = 32.0 * 32.0;
    /**
     * Disguise mobs animated by {@link #ATTACK_ANIMATION_STATUS} instead of the arm-swing animation, which the server
     * sends when the real player swings. Without the extra status packet their attack animation never plays.
     */
    private static final java.util.Set<EntityType> ATTACK_STATUS_MOBS = java.util.EnumSet.of(
        EntityType.IRON_GOLEM,
        EntityType.RAVAGER,
        EntityType.HOGLIN,
        EntityType.ZOGLIN,
        EntityType.WARDEN
    );

    /** Radius (blocks) within which a positional sound is attributed to a disguised entity. */
    private static final double POSITIONAL_SOUND_RADIUS_SQ = 1.5 * 1.5;
    /**
     * Per-tick snapshot of disguised entity positions. Positional {@code SOUND_EFFECT} packets carry no entity id and
     * are written off the main thread, so they are matched against this snapshot instead of live Bukkit entities.
     */
    private volatile Map<UUID, SoundAnchor> soundAnchors = Map.of();
    private final Map<String, Boolean> soundExistsCache = new ConcurrentHashMap<>();
    private volatile BukkitTask soundAnchorTask;
    private volatile BukkitTask equipmentPollTask;

    /** @param realPrefix sound id prefix of the real entity, e.g. {@code entity.player} */
    private record SoundAnchor(double x, double y, double z, String realPrefix, EntityType disguise) {
    }

    @Inject
    public PacketMobDisguisePort(PluginMain plugin) {
        this.plugin = plugin;
    }

    public void registerPacketListener() {
        if (packetHandle != null) {
            return;
        }
        packetHandle = PacketEvents.getAPI().getEventManager().registerListener(this, PacketListenerPriority.NORMAL);
        soundAnchorTask = plugin.getServer().getScheduler().runTaskTimer(plugin, this::snapshotSoundAnchors, 1L, 1L);
        registerVersionDependentEvents();
    }

    /** Events that only newer servers have; older ones get a fallback instead of a failing listener. */
    private void registerVersionDependentEvents() {
        // Disguises sent while the joining client was still on the loading screen may have been dropped.
        OptionalEvents.register(plugin, "io.papermc.paper.event.player.PlayerClientLoadedWorldEvent",
            EventPriority.MONITOR, false, e -> {
                if (e instanceof PlayerEvent pe) {
                    scheduleObserverHeal(pe.getPlayer().getUniqueId());
                }
            });
        boolean hasEquipmentEvent = OptionalEvents.register(plugin, "io.papermc.paper.event.entity.EntityEquipmentChangedEvent",
            EventPriority.MONITOR, true, e -> {
                if (e instanceof EntityEvent ee && ee.getEntity() instanceof LivingEntity le) {
                    onEquipmentChanged(le);
                }
            });
        if (!hasEquipmentEvent) {
            equipmentPollTask = plugin.getServer().getScheduler().runTaskTimer(plugin, this::pollEquipment, 5L, 5L);
        }
    }

    public void unregisterPacketListener() {
        if (packetHandle != null) {
            PacketEvents.getAPI().getEventManager().unregisterListener(packetHandle);
            packetHandle = null;
        }
        if (soundAnchorTask != null) {
            soundAnchorTask.cancel();
            soundAnchorTask = null;
        }
        if (equipmentPollTask != null) {
            equipmentPollTask.cancel();
            equipmentPollTask = null;
        }
        soundAnchors = Map.of();
    }

    @Override
    public boolean isMobDisguised(UUID entityUuid) {
        return mobTypeByEntityUuid.containsKey(entityUuid);
    }

    @Override
    public Optional<StoredDisguise> mobDisguiseOf(UUID entityUuid) {
        EntityType type = mobTypeByEntityUuid.get(entityUuid);
        if (type == null) {
            return Optional.empty();
        }
        PlayerModel model = playerModelByEntityUuid.get(entityUuid);
        if (model != null) {
            return Optional.of(StoredDisguise.player(model.skin(), model.shownName(), model.options(), null));
        }
        return Optional.of(StoredDisguise.mob(type, mobOptionsByEntityUuid.get(entityUuid), null));
    }

    @Override
    public void attachPlayerModel(LivingEntity subject, SkinSnapshot skin, String shownName, PlayerDisguiseOptions options) {
        if (subject instanceof Player) {
            throw new IllegalArgumentException("A player model can only be attached to a non-player entity");
        }
        UUID sid = subject.getUniqueId();
        PlayerDisguiseOptions opts = options == null ? PlayerDisguiseOptions.DEFAULT : options;
        playerModelByEntityUuid.put(sid, new PlayerModel(skin, shownName, opts, profileNameOf(shownName, opts)));
        // PLAYER as the disguise type routes every spawn/metadata rewrite below through the player-model branches.
        mobTypeByEntityUuid.put(sid, EntityType.PLAYER);
        mobOptionsByEntityUuid.put(sid, MobDisguiseOptions.DEFAULT);
        syncEntityId(subject);
        refreshEquipmentPeFromBukkit(subject);
        refreshEntityTrackers(subject);
    }

    @Override
    public void attach(LivingEntity subject, EntityType type, MobDisguiseOptions options) {
        UUID sid = subject.getUniqueId();
        PlayerModel replacedModel = playerModelByEntityUuid.remove(sid);
        if (replacedModel != null) {
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> removePlayerModelFromClients(sid, replacedModel), 5L);
        }
        mobTypeByEntityUuid.put(sid, type);
        mobOptionsByEntityUuid.put(sid, options == null ? MobDisguiseOptions.DEFAULT : options);
        syncEntityId(subject);
        if (plugin.getServer().isPrimaryThread()) {
            refreshEquipmentPeFromBukkit(subject);
        } else {
            plugin.getServer().getScheduler().runTask(plugin, () -> refreshEquipmentPeFromBukkit(subject));
        }
        refreshEntityTrackers(subject);
        if (subject instanceof Player) {
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> spawnSelfDecoy(subject), 3L);
        }
    }

    @Override
    public void detach(LivingEntity subject) {
        destroySelfDecoy(subject.getUniqueId());
        UUID sid = subject.getUniqueId();
        mobTypeByEntityUuid.remove(sid);
        mobOptionsByEntityUuid.remove(sid);
        equipmentPeByEntityUuid.remove(sid);
        disguisedEntityIds.entrySet().removeIf(e -> e.getValue().equals(sid));
        PlayerModel model = playerModelByEntityUuid.remove(sid);
        refreshEntityTrackers(subject);
        if (model != null) {
            // Only after the tracker refresh has destroyed the client entity: dropping the profile earlier would
            // make the still-spawned player model fall back to the default skin for a moment.
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> removePlayerModelFromClients(sid, model), 5L);
        }
    }

    @Override
    public void detachDecoyOnly(LivingEntity subject) {
        destroySelfDecoy(subject.getUniqueId());
        UUID sid = subject.getUniqueId();
        playerModelByEntityUuid.remove(sid);
        mobTypeByEntityUuid.remove(sid);
        mobOptionsByEntityUuid.remove(sid);
        equipmentPeByEntityUuid.remove(sid);
        disguisedEntityIds.entrySet().removeIf(e -> e.getValue().equals(sid));
    }

    @Override
    public void detachDisconnected(UUID entityUuid) {
        destroySelfDecoy(entityUuid);
        PlayerModel model = playerModelByEntityUuid.remove(entityUuid);
        if (model != null) {
            removePlayerModelFromClients(entityUuid, model);
        }
        mobTypeByEntityUuid.remove(entityUuid);
        mobOptionsByEntityUuid.remove(entityUuid);
        equipmentPeByEntityUuid.remove(entityUuid);
        disguisedEntityIds.entrySet().removeIf(e -> e.getValue().equals(entityUuid));
    }

    @Override
    public void syncNewObserver(Player observer) {
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!observer.isOnline()) {
                return;
            }
            List<Player> toRefresh = new ArrayList<>();
            for (Player disguised : plugin.getServer().getOnlinePlayers()) {
                if (!mobTypeByEntityUuid.containsKey(disguised.getUniqueId())) {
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
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (!observer.isOnline()) {
                    return;
                }
                for (Player disguised : toRefresh) {
                    if (!disguised.isValid()) {
                        continue;
                    }
                    EntityType bukkitMob = mobTypeByEntityUuid.get(disguised.getUniqueId());
                    if (bukkitMob == null) {
                        continue;
                    }
                    MobDisguiseOptions opts = mobOptionsByEntityUuid.getOrDefault(
                        disguised.getUniqueId(),
                        MobDisguiseOptions.DEFAULT
                    );
                    sendExplicitMobDisguiseSpawn(observer, disguised, disguised.getEntityId(), bukkitMob, opts);
                }
            }, 2L);
        }, 1L);
    }

    @Override
    public void setSpoofedPlayerName(UUID playerUuid, String spoofedName) {
        if (spoofedName == null || spoofedName.isBlank()) {
            spoofedNameByPlayerUuid.remove(playerUuid);
        } else {
            spoofedNameByPlayerUuid.put(playerUuid, spoofedName);
        }
    }

    @Override
    public void clearSpoofedPlayerName(UUID playerUuid) {
        spoofedNameByPlayerUuid.remove(playerUuid);
    }

    @Override
    public void applyPlayerAppearance(Player player, PlayerDisguiseOptions options) {
        UUID id = player.getUniqueId();
        clearPlayerAppearance(id);
        if (options == null) {
            return;
        }
        appearanceByPlayerUuid.put(id, options);
        appearanceEntityIds.put(player.getEntityId(), id);
        for (Player observer : player.getWorld().getPlayers()) {
            if (!observer.getUniqueId().equals(id)) {
                sendPlayerAppearance(player, observer);
            }
        }
    }

    @Override
    public void clearPlayerAppearance(UUID playerUuid) {
        PlayerDisguiseOptions old = appearanceByPlayerUuid.remove(playerUuid);
        appearanceEntityIds.values().removeIf(playerUuid::equals);
        if (old != null && !old.isNametagVisible()) {
            WrapperPlayServerTeams remove = new WrapperPlayServerTeams(
                appearanceTeam(playerUuid), WrapperPlayServerTeams.TeamMode.REMOVE, Optional.empty(), List.of()
            );
            for (Player viewer : plugin.getServer().getOnlinePlayers()) {
                PacketEvents.getAPI().getPlayerManager().sendPacketSilently(viewer, remove);
            }
        }
    }

    /** Re-keys the appearance of a respawned player, whose new entity has a new id. */
    private void rekeyPlayerAppearance(Player player) {
        UUID id = player.getUniqueId();
        if (!appearanceByPlayerUuid.containsKey(id)) {
            return;
        }
        appearanceEntityIds.values().removeIf(id::equals);
        appearanceEntityIds.put(player.getEntityId(), id);
    }

    private static String appearanceTeam(UUID playerUuid) {
        return "fd_pa_" + playerUuid.toString().replace("-", "").substring(0, 10);
    }

    /**
     * Sends the appearance options to one observer: the nameplate team, then the metadata and scale that the spawn
     * bundle of a freshly tracked player cannot be patched for. Later server updates are patched in flight.
     */
    private void sendPlayerAppearance(Player subject, Player observer) {
        UUID id = subject.getUniqueId();
        PlayerDisguiseOptions options = appearanceByPlayerUuid.get(id);
        if (options == null || !subject.isValid() || !observer.isOnline()) {
            return;
        }
        var players = PacketEvents.getAPI().getPlayerManager();
        if (!options.isNametagVisible()) {
            String spoofed = spoofedNameByPlayerUuid.get(id);
            String shownName = spoofed == null ? subject.getName() : spoofed.length() > 16 ? spoofed.substring(0, 16) : spoofed;
            players.sendPacketSilently(observer, new WrapperPlayServerTeams(
                appearanceTeam(id), WrapperPlayServerTeams.TeamMode.REMOVE, Optional.empty(), List.of()
            ));
            players.sendPacketSilently(observer, new WrapperPlayServerTeams(
                appearanceTeam(id),
                WrapperPlayServerTeams.TeamMode.CREATE,
                Optional.of(new WrapperPlayServerTeams.ScoreBoardTeamInfo(
                    Component.empty(),
                    Component.empty(),
                    Component.empty(),
                    WrapperPlayServerTeams.NameTagVisibility.NEVER,
                    WrapperPlayServerTeams.CollisionRule.ALWAYS,
                    NamedTextColor.WHITE,
                    WrapperPlayServerTeams.OptionData.NONE
                )),
                List.of(shownName)
            ));
        }
        int flags = (subject.getFireTicks() > 0 ? 0x01 : 0)
            | (subject.isSneaking() ? 0x02 : 0)
            | (subject.isSprinting() ? 0x08 : 0)
            | (subject.isSwimming() ? 0x10 : 0)
            | (subject.isInvisible() ? 0x20 : 0)
            | (subject.isGlowing() ? 0x40 : 0)
            | (subject.isGliding() ? 0x80 : 0);
        players.sendPacketSilently(observer, new WrapperPlayServerEntityMetadata(
            subject.getEntityId(), MobDisguiseSyntheticMetadata.playerAppearanceUpdate(
                players.getClientVersion(observer), flags, options
            )
        ));
        if (options.effectiveSize() != 1.0) {
            players.sendPacketSilently(observer, new WrapperPlayServerUpdateAttributes(
                subject.getEntityId(),
                List.of(new WrapperPlayServerUpdateAttributes.Property(Attributes.SCALE, options.effectiveSize(), List.of()))
            ));
        }
    }

    /** A viewer that starts tracking a skinned player (join, range, respawn) gets the appearance after the spawn. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTrackPlayer(PlayerTrackEntityEvent event) {
        if (!(event.getEntity() instanceof Player subject) || !appearanceByPlayerUuid.containsKey(subject.getUniqueId())) {
            return;
        }
        Player observer = event.getPlayer();
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> sendPlayerAppearance(subject, observer), 3L);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onRespawn(PlayerRespawnEvent event) {
        UUID sid = event.getPlayer().getUniqueId();
        scheduleObserverHeal(sid);
        rekeyPlayerAppearance(event.getPlayer());
        if (!mobTypeByEntityUuid.containsKey(sid)) {
            return;
        }
        // The respawned player is a new entity with a new id. Re-key immediately so spawn packets sent to
        // observers before the next tick are already rewritten, instead of briefly showing a real player.
        syncEntityId(event.getPlayer());
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            Player p = plugin.getServer().getPlayer(sid);
            if (p != null && mobTypeByEntityUuid.containsKey(sid)) {
                syncEntityId(p);
                refreshEquipmentPeFromBukkit(p);
                refreshEntityTrackers(p);
                // The client rebuilds its world on respawn; a decoy sent before that finishes is lost.
                plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                    Player again = plugin.getServer().getPlayer(sid);
                    if (again != null) {
                        spawnSelfDecoy(again);
                    }
                }, 3L);
            }
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onObserverTeleport(PlayerTeleportEvent event) {
        scheduleObserverHeal(event.getPlayer().getUniqueId());
    }

    /**
     * A player that respawns, changes world or teleports far away starts tracking disguised players it has never
     * seen. The vanilla spawn for those can be lost while the client is still switching levels or loading chunks,
     * leaving the disguised player invisible. Once the observer has settled, re-send the disguise to every
     * disguised player the server says it is now tracking. Two passes cover slow chunk loading.
     */
    private void scheduleObserverHeal(UUID observerUuid) {
        for (long delay : new long[] {15L, 50L}) {
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> healObserver(observerUuid), delay);
        }
    }

    private void healObserver(UUID observerUuid) {
        Player observer = plugin.getServer().getPlayer(observerUuid);
        if (observer == null || !observer.isOnline()) {
            return;
        }
        // Every disguised entity, players and plain mobs alike: a mob restored on chunk load is disguised while
        // a joining observer's client is still loading, so its re-spawn is the packet most likely to be lost.
        for (Map.Entry<UUID, EntityType> entry : mobTypeByEntityUuid.entrySet()) {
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
                entry.getValue(),
                mobOptionsByEntityUuid.getOrDefault(sid, MobDisguiseOptions.DEFAULT)
            );
        }
    }

    /** The client discards the decoy together with its world; drop the server-side record so it is rebuilt on respawn. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        Player p = event.getEntity();
        if (mobTypeByEntityUuid.containsKey(p.getUniqueId())) {
            destroySelfDecoy(p.getUniqueId());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityRemoveFromWorld(EntityRemoveFromWorldEvent event) {
        Entity e = event.getEntity();
        if (e instanceof LivingEntity && !(e instanceof Player)) {
            detachDisconnected(e.getUniqueId());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerChangedWorld(PlayerChangedWorldEvent event) {
        Player p = event.getPlayer();
        scheduleObserverHeal(p.getUniqueId());
        if (mobTypeByEntityUuid.containsKey(p.getUniqueId())) {
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                syncEntityId(p);
                refreshEquipmentPeFromBukkit(p);
                refreshEntityTrackers(p);
                plugin.getServer().getScheduler().runTaskLater(plugin, () -> spawnSelfDecoy(p), 3L);
            });
        }
    }

    /**
     * Fires before the hurt/death sound is sent, so the anchor is exact even when the entity is moving fast
     * (falls, knockback) and the per-tick snapshot would be several blocks off.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamageRefreshSoundAnchor(EntityDamageEvent event) {
        Entity entity = event.getEntity();
        EntityType disguise = mobTypeByEntityUuid.get(entity.getUniqueId());
        if (disguise == null) {
            return;
        }
        Map<UUID, SoundAnchor> next = new HashMap<>(soundAnchors);
        next.put(entity.getUniqueId(), soundAnchorOf(entity, disguise));
        soundAnchors = next;
    }

    private static SoundAnchor soundAnchorOf(Entity entity, EntityType disguise) {
        String prefix = entity instanceof Player ? "entity.player" : "entity." + entity.getType().getKey().getKey();
        return new SoundAnchor(entity.getX(), entity.getY(), entity.getZ(), prefix, disguise);
    }

    /**
     * Fires through {@link OptionalEvents} where the server has {@code EntityEquipmentChangedEvent}; elsewhere
     * {@link #pollEquipment()} covers the same ground.
     */
    private void onEquipmentChanged(LivingEntity le) {
        if (mobTypeByEntityUuid.containsKey(le.getUniqueId())) {
            refreshEquipmentPeFromBukkit(le);
        }
    }

    /** Fallback for servers without the equipment-changed event: re-reads disguised entities and applies real changes. */
    private void pollEquipment() {
        for (UUID id : mobTypeByEntityUuid.keySet()) {
            Entity e = plugin.getServer().getEntity(id);
            if (e instanceof LivingEntity le && le.isValid()) {
                EnumMap<EquipmentSlot, ItemStack> now = readEquipmentPe(le);
                if (!now.equals(equipmentPeByEntityUuid.get(id))) {
                    refreshEquipmentPeFromBukkit(le);
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onItemHeld(PlayerItemHeldEvent event) {
        Player p = event.getPlayer();
        if (mobTypeByEntityUuid.containsKey(p.getUniqueId())) {
            // The event fires before the held slot changes; read it again next tick.
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (p.isOnline()) {
                    refreshEquipmentPeFromBukkit(p);
                }
            });
        }
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getConnectionState() != ConnectionState.PLAY) {
            return;
        }
        MobDisguisePacketTrace.logClientInbound(LOG, plugin, event, "");
        swallowSelfDecoyInteraction(event);
        mirrorSelfDecoyOnMovement(event);
        onSubjectSwing(event);
    }

    /**
     * Driven by the subject's own swing packet rather than the server's {@code ENTITY_ANIMATION} echo: the server
     * never echoes the swing back to the subject (decoy), and mobs in {@link #hasSpecialAttackAnimation} need a
     * status/metadata change instead of the plain arm swing that observers receive.
     */
    private void onSubjectSwing(PacketReceiveEvent event) {
        if (event.getPacketType() != PacketType.Play.Client.ANIMATION) {
            return;
        }
        UUID subjectUuid = event.getUser().getUUID();
        EntityType disguise = mobTypeByEntityUuid.get(subjectUuid);
        if (disguise == null) {
            return;
        }
        boolean offHand;
        try {
            offHand = new WrapperPlayClientAnimation(event).getHand() == InteractionHand.OFF_HAND;
        } catch (Throwable t) {
            return;
        }
        boolean special = hasSpecialAttackAnimation(disguise);
        boolean attackEffects = special || ATTACK_SOUNDS.containsKey(disguise);
        Integer decoyId = decoyIdBySubjectUuid.get(subjectUuid);
        if (decoyId != null) {
            User user = event.getUser();
            if (special) {
                if (!offHand) {
                    playSpecialAttackAnimation(user, decoyId, disguise);
                }
            } else {
                user.sendPacketSilently(new WrapperPlayServerEntityAnimation(
                    decoyId,
                    offHand
                        ? WrapperPlayServerEntityAnimation.EntityAnimationType.SWING_OFF_HAND
                        : WrapperPlayServerEntityAnimation.EntityAnimationType.SWING_MAIN_ARM
                ));
            }
        }
        if (attackEffects && !offHand) {
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                Player subject = plugin.getServer().getPlayer(subjectUuid);
                if (subject == null || !subject.isOnline()) {
                    return;
                }
                AttackSound sound = ATTACK_SOUNDS.get(disguise);
                for (Player viewer : subject.getWorld().getPlayers()) {
                    User viewerUser = PacketEvents.getAPI().getPlayerManager().getUser(viewer);
                    if (viewerUser == null) {
                        continue;
                    }
                    // The subject's own decoy was already animated from the netty thread.
                    if (!viewer.getUniqueId().equals(subjectUuid)) {
                        playSpecialAttackAnimation(viewerUser, subject.getEntityId(), disguise);
                    }
                    if (sound != null && viewer.getLocation().distanceSquared(subject.getLocation()) <= ATTACK_SOUND_RANGE_SQ) {
                        sendAttackSound(viewerUser, subject, sound);
                    }
                }
            });
        }
    }

    private static boolean hasSpecialAttackAnimation(EntityType disguise) {
        return ATTACK_STATUS_MOBS.contains(disguise) || METADATA_ATTACK_POSES.containsKey(disguise);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDropItem(PlayerDropItemEvent event) {
        Player subject = event.getPlayer();
        EntityType disguise = mobTypeByEntityUuid.get(subject.getUniqueId());
        AttackSound sound = disguise == null ? null : THROW_SOUNDS.get(disguise);
        if (sound == null) {
            return;
        }
        for (Player viewer : subject.getWorld().getPlayers()) {
            User viewerUser = PacketEvents.getAPI().getPlayerManager().getUser(viewer);
            if (viewerUser != null && viewer.getLocation().distanceSquared(subject.getLocation()) <= ATTACK_SOUND_RANGE_SQ) {
                sendAttackSound(viewerUser, subject, sound);
            }
        }
    }

    private void sendAttackSound(User target, Player subject, AttackSound sound) {
        if (!soundExists(sound.key())) {
            return;
        }
        target.sendPacketSilently(new WrapperPlayServerSoundEffect(
            new StaticSound(new ResourceLocation("minecraft", sound.key()), null),
            sound.category(),
            new Vector3i((int) (subject.getX() * 8), (int) (subject.getY() * 8), (int) (subject.getZ() * 8)),
            1.0f,
            1.0f
        ));
    }

    private void playSpecialAttackAnimation(User target, int entityId, EntityType disguise) {
        if (ATTACK_STATUS_MOBS.contains(disguise)) {
            target.sendPacketSilently(new WrapperPlayServerEntityStatus(entityId, ATTACK_ANIMATION_STATUS));
        } else if (disguise == EntityType.GOAT) {
            target.sendPacketSilently(new WrapperPlayServerEntityStatus(entityId, GOAT_LOWER_HEAD_STATUS));
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> target.sendPacketSilently(
                new WrapperPlayServerEntityStatus(entityId, GOAT_RAISE_HEAD_STATUS)
            ), 12L);
        } else {
            MetadataPose pose = METADATA_ATTACK_POSES.get(disguise);
            if (pose != null) {
                target.sendPacketSilently(metadataPacket(entityId, pose.on()));
                plugin.getServer().getScheduler().runTaskLater(plugin, () -> target.sendPacketSilently(
                    metadataPacket(entityId, pose.off())
                ), 10L);
            }
        }
    }

    private static WrapperPlayServerEntityMetadata metadataPacket(int entityId, EntityData<?> data) {
        return new WrapperPlayServerEntityMetadata(entityId, new ArrayList<>(List.of(data)));
    }

    /** Attack pose that is a metadata value held briefly, then reset to {@code off}. */
    private record MetadataPose(EntityData<?> on, EntityData<?> off) {
    }

    /** Sound the server plays itself on attack in vanilla (the client does not synthesize these from the animation). */
    private record AttackSound(String key, SoundCategory category) {
    }

    /**
     * The decoy only exists on the subject's client, so interact/attack packets aimed at its id are
     * meaningless server-side (unknown entity). Drop them so no other packet listener/plugin sees a
     * phantom entity id. Note: the vanilla client will not offer block break/place while the crosshair
     * rests on the decoy's hitbox — that ray trace happens fully client-side and cannot be disabled
     * for a mob entity; use the {@code selfDecoy} option to turn the decoy off if that is a problem.
     */
    private void swallowSelfDecoyInteraction(PacketReceiveEvent event) {
        if (event.getPacketType() != PacketType.Play.Client.INTERACT_ENTITY) {
            return;
        }
        UUID subjectUuid = event.getUser().getUUID();
        Integer decoyId = decoyIdBySubjectUuid.get(subjectUuid);
        if (decoyId == null) {
            return;
        }
        try {
            WrapperPlayClientInteractEntity w = new WrapperPlayClientInteractEntity(event);
            if (w.getEntityId() == decoyId) {
                event.setCancelled(true);
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * The client's own movement is authoritative, so mirror the decoy onto serverbound movement packets.
     * The decoy is only known to the subject's own client; this keeps it glued to the real player position.
     */
    private void mirrorSelfDecoyOnMovement(PacketReceiveEvent event) {
        PacketTypeCommon type = event.getPacketType();
        boolean posPacket = type == PacketType.Play.Client.PLAYER_POSITION
            || type == PacketType.Play.Client.PLAYER_POSITION_AND_ROTATION;
        boolean rotPacket = type == PacketType.Play.Client.PLAYER_ROTATION
            || type == PacketType.Play.Client.PLAYER_POSITION_AND_ROTATION;
        boolean flyingOnly = type == PacketType.Play.Client.PLAYER_FLYING;
        if (!posPacket && !rotPacket && !flyingOnly) {
            return;
        }
        UUID subjectUuid = event.getUser().getUUID();
        Integer decoyId = decoyIdBySubjectUuid.get(subjectUuid);
        if (decoyId == null || flyingOnly) {
            return;
        }
        Vector3d pos = null;
        Float yaw = null;
        Float pitch = null;
        boolean onGround = false;
        try {
            if (type == PacketType.Play.Client.PLAYER_POSITION_AND_ROTATION) {
                WrapperPlayClientPlayerPositionAndRotation w = new WrapperPlayClientPlayerPositionAndRotation(event);
                pos = w.getPosition();
                yaw = w.getYaw();
                pitch = w.getPitch();
                onGround = w.isOnGround();
            } else if (type == PacketType.Play.Client.PLAYER_POSITION) {
                WrapperPlayClientPlayerPosition w = new WrapperPlayClientPlayerPosition(event);
                pos = w.getPosition();
                onGround = w.isOnGround();
            } else if (type == PacketType.Play.Client.PLAYER_ROTATION) {
                WrapperPlayClientPlayerRotation w = new WrapperPlayClientPlayerRotation(event);
                yaw = w.getYaw();
                pitch = w.getPitch();
                onGround = w.isOnGround();
            }
        } catch (Throwable t) {
            return;
        }
        if (pos == null && yaw == null) {
            return;
        }
        Player subject = plugin.getServer().getPlayer(subjectUuid);
        if (subject == null || !subject.isOnline()) {
            return;
        }
        double x = pos != null ? pos.getX() : subject.getX();
        double y = pos != null ? pos.getY() : subject.getY();
        double z = pos != null ? pos.getZ() : subject.getZ();
        float yv = yaw != null ? yaw : subject.getYaw();
        float pv = pitch != null ? pitch : subject.getPitch();
        EntityType bukkitMob = mobTypeByEntityUuid.get(subjectUuid);
        WrapperPlayServerEntityTeleport teleport = new WrapperPlayServerEntityTeleport(
            decoyId, new Vector3d(x, y, z), yv, pv, onGround
        );
        if (bukkitMob == EntityType.ENDER_DRAGON) {
            fixEnderDragonYawPitch(teleport.getYaw(), teleport.getPitch(), teleport::setYaw, teleport::setPitch);
        }
        User user = event.getUser();
        user.sendPacketSilently(teleport);
        float headYaw = bukkitMob == EntityType.ENDER_DRAGON ? wrapDegrees180(yv + 180f) : yv;
        user.sendPacketSilently(new WrapperPlayServerEntityHeadLook(decoyId, headYaw));
    }

    /**
     * Spawns a client-side-only mob at the subject's position, visible only to the subject, so they see their
     * own disguise in third person. Never registered in {@link #disguisedEntityIds}; the high random id keeps
     * it clear of the server's entity id counter.
     */
    private void spawnSelfDecoy(LivingEntity subject) {
        if (!(subject instanceof Player player) || !subject.isValid()) {
            return;
        }
        UUID sid = subject.getUniqueId();
        EntityType bukkitMob = mobTypeByEntityUuid.get(sid);
        if (bukkitMob == null) {
            return;
        }
        MobDisguiseOptions opts = mobOptionsByEntityUuid.getOrDefault(sid, MobDisguiseOptions.DEFAULT);
        if (Boolean.FALSE.equals(opts.selfDecoy())) {
            // Decoy disabled via option/API: the player just stays invisible to themselves.
            destroySelfDecoy(sid);
            sendSelfInvisibility(player, true);
            return;
        }
        destroySelfDecoy(sid);
        User user = PacketEvents.getAPI().getPlayerManager().getUser(player);
        if (user == null) {
            return;
        }
        int decoyId;
        do {
            decoyId = 1_500_000_000 + ThreadLocalRandom.current().nextInt(500_000_000);
        } while (decoyId == subject.getEntityId()
            || disguisedEntityIds.containsKey(decoyId)
            || decoyIdBySubjectUuid.containsValue(decoyId));
        UUID decoyUuid = UUID.randomUUID();
        decoyIdBySubjectUuid.put(sid, decoyId);
        decoyUuidBySubjectUuid.put(sid, decoyUuid);

        Vector3d pos = new Vector3d(subject.getX(), subject.getY(), subject.getZ());
        PacketWrapper<?> spawn = buildMobSpawnReplacement(
            decoyId, decoyUuid, pos, subject.getYaw(), subject.getPitch(), bukkitMob, opts
        );
        spawn.setServerVersion(PacketEvents.getAPI().getServerManager().getVersion());
        spawn.setClientVersion(user.getClientVersion());
        WrapperPlayServerEntityMetadata metadata = new WrapperPlayServerEntityMetadata(
            decoyId,
            new ArrayList<>(MobDisguiseSyntheticMetadata.fragment(user.getClientVersion(), bukkitMob, opts))
        );
        PacketEvents.getAPI().getPlayerManager().sendPacketSilently(player, spawn);
        PacketEvents.getAPI().getPlayerManager().sendPacketSilently(player, metadata);
        EnumMap<EquipmentSlot, ItemStack> slots = equipmentPeByEntityUuid.get(sid);
        if (slots != null && !slots.isEmpty()) {
            PacketEvents.getAPI().getPlayerManager().sendPacketSilently(
                player, new WrapperPlayServerEntityEquipment(decoyId, toOrderedEquipmentList(slots))
            );
        }
        sendSelfInvisibility(player, true);
        sendSelfDecoyTeam(player, decoyUuid, true);
    }

    private void destroySelfDecoy(UUID subjectUuid) {
        Integer decoyId = decoyIdBySubjectUuid.remove(subjectUuid);
        UUID decoyUuid = decoyUuidBySubjectUuid.remove(subjectUuid);
        if (decoyId == null) {
            return;
        }
        Player subject = plugin.getServer().getPlayer(subjectUuid);
        if (subject == null || !subject.isOnline()) {
            return;
        }
        PacketEvents.getAPI().getPlayerManager().sendPacketSilently(
            subject, new WrapperPlayServerDestroyEntities(decoyId)
        );
        sendSelfInvisibility(subject, false);
        if (decoyUuid != null) {
            sendSelfDecoyTeam(subject, decoyUuid, false);
        }
    }

    /** Entity metadata index 0 bit marking an entity invisible; applied to the subject's own entity id client-side. */
    private static final byte SELF_INVISIBLE_FLAG = 0x20;
    /** Packet-only scoreboard team (per subject) used to disable client-side pushing between player and decoy. */
    private static final String SELF_DECOY_TEAM = "fd_selfdecoy";

    /**
     * Forces the invisible bit into an outgoing {@code ENTITY_METADATA} addressed to the disguised subject for
     * their own entity id, so the client never renders the real player model/armor/held items while a decoy
     * is shown. Without this, any genuine metadata update (sneak, fire, sprint) would clear the flag again.
     */
    private static void forceSelfInvisible(WrapperPlayServerEntityMetadata w) {
        forceSelfInvisible(w.getEntityMetadata());
    }

    private static void forceSelfInvisible(List<EntityData<?>> data) {
        for (EntityData<?> d : data) {
            if (d.getIndex() == 0 && d.getValue() instanceof Byte b) {
                @SuppressWarnings("unchecked")
                EntityData<Byte> byteData = (EntityData<Byte>) d;
                byteData.setValue((byte) (b | SELF_INVISIBLE_FLAG));
                return;
            }
        }
        // No flags entry in this packet: leave it alone. Appending a bare invisible byte would overwrite the
        // client's whole flags byte (sprinting, gliding, sneaking, ...) and e.g. cancel an elytra glide.
    }

    /** The subject's real shared-flags byte (metadata index 0), so a self update never clobbers other bits. */
    private static int realSharedFlags(Player subject) {
        return (subject.getFireTicks() > 0 ? 0x01 : 0)
            | (subject.isSneaking() ? 0x02 : 0)
            | (subject.isSprinting() ? 0x08 : 0)
            | (subject.isSwimming() ? 0x10 : 0)
            | (subject.isGlowing() ? 0x40 : 0)
            | (subject.isGliding() ? 0x80 : 0);
    }

    private void sendSelfInvisibility(Player subject, boolean invisible) {
        int flags = realSharedFlags(subject) | (invisible || subject.isInvisible() ? SELF_INVISIBLE_FLAG : 0);
        WrapperPlayServerEntityMetadata meta = new WrapperPlayServerEntityMetadata(
            subject.getEntityId(),
            List.of(new EntityData<>(0, EntityDataTypes.BYTE, (byte) flags))
        );
        PacketEvents.getAPI().getPlayerManager().sendPacketSilently(subject, meta);
    }

    /**
     * Creates (or removes) a client-side-only scoreboard team containing the subject and the decoy with
     * {@code collisionRule=NEVER}, so the decoy's client-side bounding box does not push the local player.
     */
    private void sendSelfDecoyTeam(Player subject, UUID decoyUuid, boolean create) {
        WrapperPlayServerTeams packet;
        if (create) {
            WrapperPlayServerTeams.ScoreBoardTeamInfo info = new WrapperPlayServerTeams.ScoreBoardTeamInfo(
                Component.empty(),
                Component.empty(),
                Component.empty(),
                WrapperPlayServerTeams.NameTagVisibility.NEVER,
                WrapperPlayServerTeams.CollisionRule.NEVER,
                NamedTextColor.WHITE,
                WrapperPlayServerTeams.OptionData.NONE
            );
            packet = new WrapperPlayServerTeams(
                SELF_DECOY_TEAM,
                WrapperPlayServerTeams.TeamMode.CREATE,
                Optional.of(info),
                List.of(subject.getName(), decoyUuid.toString())
            );
        } else {
            packet = new WrapperPlayServerTeams(
                SELF_DECOY_TEAM,
                WrapperPlayServerTeams.TeamMode.REMOVE,
                Optional.empty(),
                List.of()
            );
        }
        PacketEvents.getAPI().getPlayerManager().sendPacketSilently(subject, packet);
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        if (event.getConnectionState() != ConnectionState.PLAY) {
            return;
        }
        if (MobDisguisePacketTrace.enabled(plugin) && MobDisguisePacketTrace.allPlayTraffic(plugin)) {
            MobDisguisePacketTrace.logServerOutbound(LOG, plugin, event, "");
        }
        if (event.getPacketType() == PacketType.Play.Server.BUNDLE) {
            if (handleBundleMobDisguise(event)) {
                return;
            }
        }
        if (event.getPacketType() == PacketType.Play.Server.PLAYER_INFO_UPDATE) {
            WrapperPlayServerPlayerInfoUpdate tab = new WrapperPlayServerPlayerInfoUpdate(event);
            if (rewritePlayerInfoUpdateForMobSubjects(tab, event.getUser().getUUID())) {
                event.markForReEncode(true);
                MobDisguisePacketTrace.logServerOutbound(LOG, plugin, event, "disguise: PLAYER_INFO_UPDATE name rewrite");
            }
            return;
        }
        if (event.getPacketType() == PacketType.Play.Server.PLAYER_INFO) {
            WrapperPlayServerPlayerInfo tab = new WrapperPlayServerPlayerInfo(event);
            if (rewriteLegacyPlayerInfoForMobSubjects(tab, event.getUser().getUUID())) {
                event.markForReEncode(true);
                MobDisguisePacketTrace.logServerOutbound(LOG, plugin, event, "disguise: PLAYER_INFO name rewrite");
            }
            return;
        }
        if (event.getPacketType() == PacketType.Play.Server.SPAWN_PLAYER) {
            WrapperPlayServerSpawnPlayer w = new WrapperPlayServerSpawnPlayer(event);
            if (rewriteIfDisguised(w.getEntityId())) {
                if (isOutgoingToDisguisedSubjectSelf(event, w.getEntityId())) {
                    return;
                }
                int eid = w.getEntityId();
                EntityType bukkitMob = bukkitMobType(eid);
                UUID uuid = w.getUUID();
                Vector3d p = w.getPosition();
                Vector3d pos = new Vector3d(p.getX(), p.getY(), p.getZ());
                float yaw = w.getYaw();
                float pitch = w.getPitch();
                User user = event.getUser();
                ServerVersion serverVersion = event.getServerVersion();
                MobDisguiseOptions disguiseOpts = optionsForEntityId(eid);
                PacketWrapper<?> replacement = buildMobSpawnReplacement(
                    eid,
                    uuid,
                    pos,
                    yaw,
                    pitch,
                    bukkitMob,
                    disguiseOpts
                );
                replacement.setServerVersion(serverVersion);
                replacement.setClientVersion(user.getClientVersion());
                event.setCancelled(true);
                MobDisguisePacketTrace.logServerOutbound(
                    LOG,
                    plugin,
                    event,
                    "mob disguise: cancelled SPAWN_PLAYER; postTask mob spawn eid=" + eid + " type=" + bukkitMob
                );
                sendReplacementAfterPipeline(event, replacement);
            }
            return;
        }
        if (event.getPacketType() == PacketType.Play.Server.SPAWN_ENTITY) {
            WrapperPlayServerSpawnEntity w = new WrapperPlayServerSpawnEntity(event);
            if (rewriteIfDisguised(w.getEntityId())) {
                if (isOutgoingToDisguisedSubjectSelf(event, w.getEntityId())) {
                    return;
                }
                int eid = w.getEntityId();
                EntityType bukkitMob = bukkitMobType(eid);
                UUID subjectUuid = disguisedEntityIds.get(eid);
                UUID uuid = w.getUUID().orElse(subjectUuid);
                Vector3d p = w.getPosition();
                Vector3d pos = new Vector3d(p.getX(), p.getY(), p.getZ());
                float yaw = w.getYaw();
                float pitch = w.getPitch();
                User user = event.getUser();
                ServerVersion serverVersion = event.getServerVersion();
                MobDisguiseOptions disguiseOpts = optionsForEntityId(eid);
                PacketWrapper<?> replacement = buildMobSpawnReplacement(
                    eid,
                    uuid,
                    pos,
                    yaw,
                    pitch,
                    bukkitMob,
                    disguiseOpts
                );
                replacement.setServerVersion(serverVersion);
                replacement.setClientVersion(user.getClientVersion());
                event.setCancelled(true);
                MobDisguisePacketTrace.logServerOutbound(
                    LOG,
                    plugin,
                    event,
                    "mob disguise: cancelled SPAWN_ENTITY; postTask mob spawn eid=" + eid + " type=" + bukkitMob
                );
                sendReplacementAfterPipeline(event, replacement);
            }
            return;
        }
        if (event.getPacketType() == PacketType.Play.Server.SPAWN_LIVING_ENTITY) {
            WrapperPlayServerSpawnLivingEntity w = new WrapperPlayServerSpawnLivingEntity(event);
            if (rewriteIfDisguised(w.getEntityId())) {
                if (isOutgoingToDisguisedSubjectSelf(event, w.getEntityId())) {
                    return;
                }
                EntityType bukkitMob = bukkitMobType(w.getEntityId());
                w.setEntityType(MobDisguiseEntityMapping.toPacketEntityType(bukkitMob));
                ClientVersion cv = event.getUser().getClientVersion();
                w.setEntityMetadata(new ArrayList<>(
                    disguiseMetadata(cv, w.getEntityId())
                ));
                if (bukkitMob == EntityType.ENDER_DRAGON) {
                    fixEnderDragonLivingSpawnAngles(w);
                }
                event.markForReEncode(true);
            }
            return;
        }
        if (event.getPacketType() == PacketType.Play.Server.ENTITY_METADATA) {
            WrapperPlayServerEntityMetadata w = new WrapperPlayServerEntityMetadata(event);
            if (rewriteIfDisguised(w.getEntityId())) {
                int eid = w.getEntityId();
                if (isOutgoingToDisguisedSubjectSelf(event, eid)) {
                    forceSelfInvisible(w);
                    event.markForReEncode(true);
                    return;
                }
                EntityType bukkitMob = bukkitMobType(eid);
                ClientVersion cv = event.getUser().getClientVersion();
                w.setEntityMetadata(new ArrayList<>(
                    disguiseMetadata(cv, eid)
                ));
                event.markForReEncode(true);
                MobDisguisePacketTrace.logServerOutbound(
                    LOG,
                    plugin,
                    event,
                    "mob disguise: ENTITY_METADATA rewrite eid=" + eid + " type=" + bukkitMob
                );
                return;
            }
            UUID skinnedPlayer = appearanceEntityIds.get(w.getEntityId());
            PlayerDisguiseOptions appearance = skinnedPlayer == null ? null : appearanceByPlayerUuid.get(skinnedPlayer);
            if (appearance != null && !skinnedPlayer.equals(event.getUser().getUUID())) {
                List<EntityData<?>> patched = MobDisguiseSyntheticMetadata.patchPlayerMetadata(w.getEntityMetadata(), appearance);
                if (patched != null) {
                    w.setEntityMetadata(patched);
                    event.markForReEncode(true);
                }
            }
            return;
        }
        if (event.getPacketType() == PacketType.Play.Server.ENTITY_EQUIPMENT) {
            WrapperPlayServerEntityEquipment w = new WrapperPlayServerEntityEquipment(event);
            if (rewriteIfDisguised(w.getEntityId())) {
                int eidEq = w.getEntityId();
                if (isOutgoingToDisguisedSubjectSelf(event, eidEq)) {
                    UUID selfUuid = disguisedEntityIds.get(eidEq);
                    EnumMap<EquipmentSlot, ItemStack> selfSlots = equipmentPeByEntityUuid.computeIfAbsent(
                        selfUuid,
                        u -> new EnumMap<>(EquipmentSlot.class)
                    );
                    for (Equipment e : w.getEquipment()) {
                        ItemStack it = e.getItem();
                        selfSlots.put(e.getSlot(), it == null ? ItemStack.EMPTY : it.copy());
                    }
                    // Self equipment is passed through untouched: the client needs its real chestplate to
                    // keep gliding with an elytra (an empty chest slot makes it cancel the glide every tick).
                    Integer decoyId = decoyIdBySubjectUuid.get(selfUuid);
                    Player selfPlayer = event.getPlayer();
                    if (decoyId != null && selfPlayer != null) {
                        PacketEvents.getAPI().getPlayerManager().sendPacketSilently(
                            selfPlayer,
                            new WrapperPlayServerEntityEquipment(decoyId, toOrderedEquipmentList(selfSlots))
                        );
                    }
                    return;
                }
                UUID subjectUuid = disguisedEntityIds.get(eidEq);
                EnumMap<EquipmentSlot, ItemStack> slots = equipmentPeByEntityUuid.computeIfAbsent(
                    subjectUuid,
                    u -> new EnumMap<>(EquipmentSlot.class)
                );
                if (slots.isEmpty()) {
                    plugin.getServer().getScheduler().runTask(plugin, () -> {
                        LivingEntity le = resolveDisguisedLivingOnMain(w.getEntityId());
                        if (le != null && le.isValid()) {
                            refreshEquipmentPeFromBukkit(le);
                        }
                    });
                    return;
                } else {
                    for (Equipment e : w.getEquipment()) {
                        ItemStack it = e.getItem();
                        slots.put(e.getSlot(), it == null ? ItemStack.EMPTY : it.copy());
                    }
                    w.setEquipment(toOrderedEquipmentList(slots));
                    event.markForReEncode(true);
                }
            }
            return;
        }
        if (event.getPacketType() == PacketType.Play.Server.SOUND_EFFECT) {
            WrapperPlayServerSoundEffect w = new WrapperPlayServerSoundEffect(event);
            Sound mapped = mapPositionalDisguiseSound(w.getSound(), w.getEffectPosition());
            if (mapped != null) {
                w.setSound(mapped);
                event.markForReEncode(true);
            }
            return;
        }
        if (event.getPacketType() == PacketType.Play.Server.ENTITY_SOUND_EFFECT) {
            WrapperPlayServerEntitySoundEffect w = new WrapperPlayServerEntitySoundEffect(event);
            if (rewriteIfDisguised(w.getEntityId())) {
                Sound mapped = mapDisguiseSound(w.getSound(), bukkitMobType(w.getEntityId()));
                if (mapped != null) {
                    w.setSound(mapped);
                    event.markForReEncode(true);
                }
            }
            return;
        }
        if (event.getPacketType() == PacketType.Play.Server.ENTITY_TELEPORT) {
            WrapperPlayServerEntityTeleport w = new WrapperPlayServerEntityTeleport(event);
            if (rewriteIfDisguised(w.getEntityId()) && isEnderDragon(w.getEntityId())) {
                fixEnderDragonYawPitch(w.getYaw(), w.getPitch(), w::setYaw, w::setPitch);
                event.markForReEncode(true);
            }
            return;
        }
        if (event.getPacketType() == PacketType.Play.Server.ENTITY_ROTATION) {
            WrapperPlayServerEntityRotation w = new WrapperPlayServerEntityRotation(event);
            if (rewriteIfDisguised(w.getEntityId()) && isEnderDragon(w.getEntityId())) {
                fixEnderDragonYawPitch(w.getYaw(), w.getPitch(), w::setYaw, w::setPitch);
                event.markForReEncode(true);
            }
            return;
        }
        if (event.getPacketType() == PacketType.Play.Server.ENTITY_HEAD_LOOK) {
            WrapperPlayServerEntityHeadLook w = new WrapperPlayServerEntityHeadLook(event);
            if (rewriteIfDisguised(w.getEntityId()) && isEnderDragon(w.getEntityId())) {
                w.setHeadYaw(wrapDegrees180(w.getHeadYaw() + 180f));
                event.markForReEncode(true);
            }
            return;
        }
        if (event.getPacketType() == PacketType.Play.Server.ENTITY_RELATIVE_MOVE_AND_ROTATION) {
            WrapperPlayServerEntityRelativeMoveAndRotation w = new WrapperPlayServerEntityRelativeMoveAndRotation(event);
            if (rewriteIfDisguised(w.getEntityId()) && isEnderDragon(w.getEntityId())) {
                fixEnderDragonYawPitch(w.getYaw(), w.getPitch(), w::setYaw, w::setPitch);
                event.markForReEncode(true);
            }
            return;
        }
        if (event.getPacketType() == PacketType.Play.Server.ENTITY_POSITION_SYNC) {
            WrapperPlayServerEntityPositionSync w = new WrapperPlayServerEntityPositionSync(event);
            if (rewriteIfDisguised(w.getId()) && isEnderDragon(w.getId())) {
                EntityPositionData v = w.getValues();
                fixEnderDragonYawPitch(v.getYaw(), v.getPitch(), v::setYaw, v::setPitch);
                event.markForReEncode(true);
            }
        }
    }

    private boolean rewriteIfDisguised(int entityId) {
        UUID subjectUuid = disguisedEntityIds.get(entityId);
        if (subjectUuid == null) {
            return false;
        }
        return mobTypeByEntityUuid.get(subjectUuid) != null;
    }

    /**
     * The local client always keeps its own connection entity as a {@code Player}. Rewriting that entity to mob
     * metadata/spawn would mismatch indices; sending {@code remove_entities} for the real player id breaks the
     * connection. Skip all disguised-entity rewrites for packets addressed to the disguised subject themselves.
     */
    private boolean isOutgoingToDisguisedSubjectSelf(PacketSendEvent event, int entityId) {
        UUID subjectUuid = disguisedEntityIds.get(entityId);
        return subjectUuid != null && event.getUser().getUUID().equals(subjectUuid);
    }

    /**
     * Delivers via {@code sendPacketSilently(observer, packet)} after
     * the send pipeline, so the replacement is not re-entrant with the encoder. Falls back to {@link User} when there
     * is no Bukkit {@link Player} (e.g. non-player pipeline).
     */
    private void sendReplacementAfterPipeline(PacketSendEvent event, PacketWrapper<?> replacement) {
        UUID spawnedUuid = replacement instanceof WrapperPlayServerSpawnEntity se ? se.getUUID().orElse(null) : null;
        int spawnedId = replacement instanceof WrapperPlayServerSpawnEntity se ? se.getEntityId() : -1;
        event.getPostTasks().add(() -> {
            for (PacketWrapper<?> prelude : playerModelPrelude(spawnedUuid)) {
                stamp(prelude, event.getServerVersion(), event.getUser().getClientVersion());
                sendSilentlyToObserver(event, prelude);
            }
            sendSilentlyToObserver(event, replacement);
            for (PacketWrapper<?> postlude : playerModelPostlude(spawnedUuid, spawnedId)) {
                stamp(postlude, event.getServerVersion(), event.getUser().getClientVersion());
                sendSilentlyToObserver(event, postlude);
            }
        });
    }

    /** Adds {@code replacement} to a bundle's output, with the player-model packets it depends on around it. */
    private void addSpawnReplacement(List<Object> outPackets, PacketSendEvent event, PacketWrapper<?> replacement) {
        UUID spawnedUuid = replacement instanceof WrapperPlayServerSpawnEntity se ? se.getUUID().orElse(null) : null;
        int spawnedId = replacement instanceof WrapperPlayServerSpawnEntity se ? se.getEntityId() : -1;
        ClientVersion cv = event.getUser().getClientVersion();
        for (PacketWrapper<?> prelude : playerModelPrelude(spawnedUuid)) {
            stamp(prelude, event.getServerVersion(), cv);
            outPackets.add(prelude);
        }
        outPackets.add(replacement);
        for (PacketWrapper<?> postlude : playerModelPostlude(spawnedUuid, spawnedId)) {
            stamp(postlude, event.getServerVersion(), cv);
            outPackets.add(postlude);
        }
    }

    /**
     * Never pass a Bukkit {@link Player} into {@code ProtocolManager#getUser} — it expects a Netty channel.
     */
    private void sendSilentlyToObserver(PacketSendEvent event, Object packetOrBuffer) {
        if (MobDisguisePacketTrace.enabled(plugin) && packetOrBuffer instanceof PacketWrapper<?> w) {
            PacketTypeCommon syntheticType = w.getPacketTypeData().getPacketType();
            LOG.info(
                "[MobDisguise][POST-PIPELINE SEND] observer={} user={} syntheticType={}",
                MobDisguisePacketTrace.observerLabel(event),
                event.getUser().getUUID(),
                syntheticType == null ? "?" : MobDisguisePacketTrace.typeName(syntheticType)
            );
        }
        Player observer = event.getPlayer();
        User user = event.getUser();
        if (observer != null) {
            PacketEvents.getAPI().getPlayerManager().sendPacketSilently(observer, packetOrBuffer);
        } else if (packetOrBuffer instanceof PacketWrapper<?> w) {
            user.sendPacketSilently(w);
        } else {
            user.sendPacketSilently(packetOrBuffer);
        }
    }

    /**
     * Paper often wraps entity spawns in {@link PacketType.Play.Server#BUNDLE}; those inner spawns never hit a
     * top-level {@code SPAWN_*} listener. Parse the bundle on a duplicate buffer, then cancel and re-inject sub-packets
     * (raw or rewritten) in order, using immediate {@code sendPacketSilently}.
     */
    private boolean handleBundleMobDisguise(PacketSendEvent event) {
        Object buf = event.getByteBuf();
        if (ByteBufHelper.readableBytes(buf) < 1) {
            return false;
        }
        Object dup = ByteBufHelper.retainedDuplicate(buf);
        try {
            int count;
            try {
                count = ByteBufHelper.readVarInt(dup);
            } catch (IndexOutOfBoundsException e) {
                return false;
            }
            if (count < 0 || count > 4096) {
                return false;
            }
            List<Object> outPackets = new ArrayList<>(count);
            boolean changed = false;
            for (int i = 0; i < count; i++) {
                int packetBegin = ByteBufHelper.readerIndex(dup);
                if (packetBegin >= ByteBufHelper.writerIndex(dup)) {
                    return false;
                }
                Object one = ByteBufHelper.retainedDuplicate(dup);
                ByteBufHelper.readerIndex(one, packetBegin);
                final PacketSendEvent subEvent;
                try {
                    subEvent = EventCreationUtil.createSendEvent(
                        event.getChannel(),
                        event.getUser(),
                        event.getPlayer(),
                        one,
                        true
                    );
                } catch (PacketProcessException e) {
                    ByteBufHelper.release(one);
                    return false;
                }
                PacketTypeCommon subType = subEvent.getPacketType();

                if (subType == PacketType.Play.Server.SPAWN_PLAYER) {
                    WrapperPlayServerSpawnPlayer w = new WrapperPlayServerSpawnPlayer(subEvent);
                    int packetEnd = ByteBufHelper.readerIndex(one);
                    int consumed = packetEnd - packetBegin;
                    ByteBufHelper.release(one);
                    ByteBufHelper.readerIndex(dup, packetEnd);
                    if (rewriteIfDisguised(w.getEntityId())) {
                        if (isOutgoingToDisguisedSubjectSelf(event, w.getEntityId())) {
                            changed = true;
                            forceSelfInvisible(w.getEntityMetadata());
                            WrapperPlayServerEntityMetadata metaOut = new WrapperPlayServerEntityMetadata(
                                w.getEntityId(),
                                new ArrayList<>(w.getEntityMetadata())
                            );
                            metaOut.setServerVersion(event.getServerVersion());
                            metaOut.setClientVersion(event.getUser().getClientVersion());
                            outPackets.add(metaOut);
                        } else {
                            changed = true;
                            int eid = w.getEntityId();
                            EntityType bukkitMob = bukkitMobType(eid);
                            Vector3d p = w.getPosition();
                            Vector3d pos = new Vector3d(p.getX(), p.getY(), p.getZ());
                            MobDisguiseOptions disguiseOpts = optionsForEntityId(eid);
                            PacketWrapper<?> replacement = buildMobSpawnReplacement(
                                eid,
                                w.getUUID(),
                                pos,
                                w.getYaw(),
                                w.getPitch(),
                                bukkitMob,
                                disguiseOpts
                            );
                            replacement.setServerVersion(event.getServerVersion());
                            replacement.setClientVersion(event.getUser().getClientVersion());
                            addSpawnReplacement(outPackets, event, replacement);
                        }
                    } else {
                        ByteBufHelper.readerIndex(buf, packetBegin);
                        outPackets.add(ByteBufHelper.readSlice(buf, consumed));
                    }
                } else if (subType == PacketType.Play.Server.SPAWN_ENTITY) {
                    WrapperPlayServerSpawnEntity w = new WrapperPlayServerSpawnEntity(subEvent);
                    int packetEnd = ByteBufHelper.readerIndex(one);
                    int consumed = packetEnd - packetBegin;
                    ByteBufHelper.release(one);
                    ByteBufHelper.readerIndex(dup, packetEnd);
                    if (rewriteIfDisguised(w.getEntityId())) {
                        if (isOutgoingToDisguisedSubjectSelf(event, w.getEntityId())) {
                            ByteBufHelper.readerIndex(buf, packetBegin);
                            outPackets.add(ByteBufHelper.readSlice(buf, consumed));
                        } else {
                            changed = true;
                            int eid = w.getEntityId();
                            EntityType bukkitMob = bukkitMobType(eid);
                            UUID subjectUuid = disguisedEntityIds.get(eid);
                            UUID uuid = w.getUUID().orElse(subjectUuid);
                            Vector3d p = w.getPosition();
                            Vector3d pos = new Vector3d(p.getX(), p.getY(), p.getZ());
                            MobDisguiseOptions disguiseOpts = optionsForEntityId(eid);
                            PacketWrapper<?> replacement = buildMobSpawnReplacement(
                                eid,
                                uuid,
                                pos,
                                w.getYaw(),
                                w.getPitch(),
                                bukkitMob,
                                disguiseOpts
                            );
                            replacement.setServerVersion(event.getServerVersion());
                            replacement.setClientVersion(event.getUser().getClientVersion());
                            addSpawnReplacement(outPackets, event, replacement);
                        }
                    } else {
                        ByteBufHelper.readerIndex(buf, packetBegin);
                        outPackets.add(ByteBufHelper.readSlice(buf, consumed));
                    }
                } else if (subType == PacketType.Play.Server.SPAWN_LIVING_ENTITY) {
                    WrapperPlayServerSpawnLivingEntity w = new WrapperPlayServerSpawnLivingEntity(subEvent);
                    int packetEnd = ByteBufHelper.readerIndex(one);
                    int consumed = packetEnd - packetBegin;
                    ByteBufHelper.release(one);
                    ByteBufHelper.readerIndex(dup, packetEnd);
                    if (rewriteIfDisguised(w.getEntityId())) {
                        if (isOutgoingToDisguisedSubjectSelf(event, w.getEntityId())) {
                            ByteBufHelper.readerIndex(buf, packetBegin);
                            outPackets.add(ByteBufHelper.readSlice(buf, consumed));
                        } else {
                            changed = true;
                            EntityType bukkitMob = bukkitMobType(w.getEntityId());
                            w.setEntityType(MobDisguiseEntityMapping.toPacketEntityType(bukkitMob));
                            ClientVersion cv = event.getUser().getClientVersion();
                            w.setEntityMetadata(new ArrayList<>(
                                disguiseMetadata(cv, w.getEntityId())
                            ));
                            if (bukkitMob == EntityType.ENDER_DRAGON) {
                                fixEnderDragonLivingSpawnAngles(w);
                            }
                            WrapperPlayServerSpawnLivingEntity copy = new WrapperPlayServerSpawnLivingEntity(
                                w.getEntityId(),
                                w.getEntityUUID(),
                                w.getEntityType(),
                                w.getPosition(),
                                w.getYaw(),
                                w.getPitch(),
                                w.getHeadPitch(),
                                w.getVelocity(),
                                new ArrayList<>(w.getEntityMetadata())
                            );
                            copy.setServerVersion(event.getServerVersion());
                            copy.setClientVersion(event.getUser().getClientVersion());
                            outPackets.add(copy);
                        }
                    } else {
                        ByteBufHelper.readerIndex(buf, packetBegin);
                        outPackets.add(ByteBufHelper.readSlice(buf, consumed));
                    }
                } else if (subType == PacketType.Play.Server.ENTITY_METADATA) {
                    WrapperPlayServerEntityMetadata w = new WrapperPlayServerEntityMetadata(subEvent);
                    int packetEnd = ByteBufHelper.readerIndex(one);
                    int consumed = packetEnd - packetBegin;
                    ByteBufHelper.release(one);
                    ByteBufHelper.readerIndex(dup, packetEnd);
                    if (rewriteIfDisguised(w.getEntityId())) {
                        if (isOutgoingToDisguisedSubjectSelf(event, w.getEntityId())) {
                            changed = true;
                            forceSelfInvisible(w);
                            WrapperPlayServerEntityMetadata selfMeta = new WrapperPlayServerEntityMetadata(
                                w.getEntityId(),
                                new ArrayList<>(w.getEntityMetadata())
                            );
                            selfMeta.setServerVersion(event.getServerVersion());
                            selfMeta.setClientVersion(event.getUser().getClientVersion());
                            outPackets.add(selfMeta);
                        } else {
                            changed = true;
                            int eidMeta = w.getEntityId();
                            EntityType bukkitMobMeta = bukkitMobType(eidMeta);
                            ClientVersion cvMeta = event.getUser().getClientVersion();
                            WrapperPlayServerEntityMetadata metaOut = new WrapperPlayServerEntityMetadata(
                                eidMeta,
                                new ArrayList<>(disguiseMetadata(cvMeta, eidMeta))
                            );
                            metaOut.setServerVersion(event.getServerVersion());
                            metaOut.setClientVersion(cvMeta);
                            outPackets.add(metaOut);
                        }
                    } else {
                        ByteBufHelper.readerIndex(buf, packetBegin);
                        outPackets.add(ByteBufHelper.readSlice(buf, consumed));
                    }
                } else if (subType == PacketType.Play.Server.ENTITY_EQUIPMENT) {
                    WrapperPlayServerEntityEquipment w = new WrapperPlayServerEntityEquipment(subEvent);
                    int packetEnd = ByteBufHelper.readerIndex(one);
                    int consumed = packetEnd - packetBegin;
                    ByteBufHelper.release(one);
                    ByteBufHelper.readerIndex(dup, packetEnd);
                    int eidEq = w.getEntityId();
                    if (rewriteIfDisguised(eidEq) && isOutgoingToDisguisedSubjectSelf(event, eidEq)) {
                        changed = true;
                        UUID selfUuid = disguisedEntityIds.get(eidEq);
                        EnumMap<EquipmentSlot, ItemStack> selfSlots = equipmentPeByEntityUuid.computeIfAbsent(
                            selfUuid,
                            u -> new EnumMap<>(EquipmentSlot.class)
                        );
                        for (Equipment e : w.getEquipment()) {
                            ItemStack it = e.getItem();
                            selfSlots.put(e.getSlot(), it == null ? ItemStack.EMPTY : it.copy());
                        }
                        // Self equipment passes through untouched (the client needs its real elytra to glide).
                        WrapperPlayServerEntityEquipment eqOut = new WrapperPlayServerEntityEquipment(
                            eidEq, w.getEquipment()
                        );
                        eqOut.setServerVersion(event.getServerVersion());
                        eqOut.setClientVersion(event.getUser().getClientVersion());
                        outPackets.add(eqOut);
                        Integer decoyId = decoyIdBySubjectUuid.get(selfUuid);
                        Player selfPlayer = event.getPlayer();
                        if (decoyId != null && selfPlayer != null) {
                            WrapperPlayServerEntityEquipment decoyEq = new WrapperPlayServerEntityEquipment(
                                decoyId,
                                toOrderedEquipmentList(selfSlots)
                            );
                            decoyEq.setServerVersion(event.getServerVersion());
                            decoyEq.setClientVersion(event.getUser().getClientVersion());
                            outPackets.add(decoyEq);
                        }
                    } else if (rewriteIfDisguised(eidEq)) {
                        UUID subjectUuidEq = disguisedEntityIds.get(eidEq);
                        EnumMap<EquipmentSlot, ItemStack> slotsEq = equipmentPeByEntityUuid.get(subjectUuidEq);
                        if (slotsEq == null || slotsEq.isEmpty()) {
                            MobDisguisePacketTrace.logServerOutbound(
                                LOG,
                                plugin,
                                event,
                                "bundle ENTITY_EQUIPMENT eid=" + eidEq + " passthrough (equipment cache empty)"
                            );
                            ByteBufHelper.readerIndex(buf, packetBegin);
                            outPackets.add(ByteBufHelper.readSlice(buf, consumed));
                        } else {
                            changed = true;
                            for (Equipment e : w.getEquipment()) {
                                ItemStack it = e.getItem();
                                slotsEq.put(e.getSlot(), it == null ? ItemStack.EMPTY : it.copy());
                            }
                            WrapperPlayServerEntityEquipment eqOut = new WrapperPlayServerEntityEquipment(
                                eidEq,
                                toOrderedEquipmentList(slotsEq)
                            );
                            eqOut.setServerVersion(event.getServerVersion());
                            eqOut.setClientVersion(event.getUser().getClientVersion());
                            outPackets.add(eqOut);
                        }
                    } else {
                        ByteBufHelper.readerIndex(buf, packetBegin);
                        outPackets.add(ByteBufHelper.readSlice(buf, consumed));
                    }
                } else if (subType == PacketType.Play.Server.SOUND_EFFECT) {
                    WrapperPlayServerSoundEffect w = new WrapperPlayServerSoundEffect(subEvent);
                    int packetEnd = ByteBufHelper.readerIndex(one);
                    int consumed = packetEnd - packetBegin;
                    ByteBufHelper.release(one);
                    ByteBufHelper.readerIndex(dup, packetEnd);
                    Sound mapped = mapPositionalDisguiseSound(w.getSound(), w.getEffectPosition());
                    if (mapped != null) {
                        changed = true;
                        WrapperPlayServerSoundEffect soundOut = new WrapperPlayServerSoundEffect(
                            mapped,
                            w.getSoundCategory(),
                            w.getEffectPosition(),
                            w.getVolume(),
                            w.getPitch(),
                            w.getSeed()
                        );
                        soundOut.setServerVersion(event.getServerVersion());
                        soundOut.setClientVersion(event.getUser().getClientVersion());
                        outPackets.add(soundOut);
                    } else {
                        ByteBufHelper.readerIndex(buf, packetBegin);
                        outPackets.add(ByteBufHelper.readSlice(buf, consumed));
                    }
                } else if (subType == PacketType.Play.Server.ENTITY_SOUND_EFFECT) {
                    WrapperPlayServerEntitySoundEffect w = new WrapperPlayServerEntitySoundEffect(subEvent);
                    int packetEnd = ByteBufHelper.readerIndex(one);
                    int consumed = packetEnd - packetBegin;
                    ByteBufHelper.release(one);
                    ByteBufHelper.readerIndex(dup, packetEnd);
                    if (rewriteIfDisguised(w.getEntityId())) {
                        Sound mapped = mapDisguiseSound(w.getSound(), bukkitMobType(w.getEntityId()));
                        if (mapped != null) {
                            changed = true;
                            WrapperPlayServerEntitySoundEffect soundOut = new WrapperPlayServerEntitySoundEffect(
                                mapped,
                                w.getSoundCategory(),
                                w.getEntityId(),
                                w.getVolume(),
                                w.getPitch(),
                                w.getSeed()
                            );
                            soundOut.setServerVersion(event.getServerVersion());
                            soundOut.setClientVersion(event.getUser().getClientVersion());
                            outPackets.add(soundOut);
                        } else {
                            ByteBufHelper.readerIndex(buf, packetBegin);
                            outPackets.add(ByteBufHelper.readSlice(buf, consumed));
                        }
                    } else {
                        ByteBufHelper.readerIndex(buf, packetBegin);
                        outPackets.add(ByteBufHelper.readSlice(buf, consumed));
                    }
                } else {
                    Class<? extends PacketWrapper<?>> clazz = subType.getWrapperClass();
                    if (clazz == null) {
                        ByteBufHelper.release(one);
                        return false;
                    }
                    try {
                        clazz.getConstructor(PacketSendEvent.class).newInstance(subEvent);
                    } catch (ReflectiveOperationException e) {
                        ByteBufHelper.release(one);
                        return false;
                    }
                    int packetEnd = ByteBufHelper.readerIndex(one);
                    int consumed = packetEnd - packetBegin;
                    ByteBufHelper.release(one);
                    ByteBufHelper.readerIndex(dup, packetEnd);
                    ByteBufHelper.readerIndex(buf, packetBegin);
                    outPackets.add(ByteBufHelper.readSlice(buf, consumed));
                }
            }
            if (!changed) {
                return false;
            }
            event.setCancelled(true);
            MobDisguisePacketTrace.logServerOutbound(
                LOG,
                plugin,
                event,
                "bundle cancelled; resending " + outPackets.size() + " sub-packets (spawn/meta/equipment rewritten for mob disguise)"
            );
            event.getPostTasks().add(() -> {
                for (Object part : outPackets) {
                    sendSilentlyToObserver(event, part);
                }
            });
            return true;
        } catch (IndexOutOfBoundsException e) {
            return false;
        } finally {
            ByteBufHelper.release(dup);
        }
    }

    private boolean isEnderDragon(int entityId) {
        UUID sid = disguisedEntityIds.get(entityId);
        return sid != null && mobTypeByEntityUuid.get(sid) == EntityType.ENDER_DRAGON;
    }

    private LivingEntity resolveDisguisedLivingOnMain(int entityId) {
        if (!plugin.getServer().isPrimaryThread()) {
            return null;
        }
        UUID subjectUuid = disguisedEntityIds.get(entityId);
        if (subjectUuid == null) {
            return null;
        }
        for (org.bukkit.World w : plugin.getServer().getWorlds()) {
            Entity e = w.getEntity(subjectUuid);
            if (e instanceof LivingEntity le) {
                return le;
            }
        }
        return null;
    }

    private void refreshEquipmentPeFromBukkit(LivingEntity subject) {
        if (!subject.isValid()) {
            return;
        }
        if (!mobTypeByEntityUuid.containsKey(subject.getUniqueId())) {
            return;
        }
        EnumMap<EquipmentSlot, ItemStack> m = readEquipmentPe(subject);
        equipmentPeByEntityUuid.put(subject.getUniqueId(), m);
        syncDecoyEquipment(subject.getUniqueId(), m);
    }

    private EnumMap<EquipmentSlot, ItemStack> readEquipmentPe(LivingEntity subject) {
        EntityEquipment be = subject.getEquipment();
        EnumMap<EquipmentSlot, ItemStack> m = new EnumMap<>(EquipmentSlot.class);
        if (be == null) {
            for (EquipmentSlot s : EQUIPMENT_WRITE_ORDER) {
                m.put(s, ItemStack.EMPTY);
            }
        } else {
            m.put(EquipmentSlot.MAIN_HAND, peItem(mainHandBukkitStack(subject, be)));
            m.put(EquipmentSlot.OFF_HAND, peItem(be.getItemInOffHand()));
            m.put(EquipmentSlot.BOOTS, peItem(be.getBoots()));
            m.put(EquipmentSlot.LEGGINGS, peItem(be.getLeggings()));
            m.put(EquipmentSlot.CHEST_PLATE, peItem(be.getChestplate()));
            m.put(EquipmentSlot.HELMET, peItem(be.getHelmet()));
        }
        return m;
    }

    /** The decoy only exists client-side, so it gets no vanilla equipment broadcasts and must be updated by hand. */
    private void syncDecoyEquipment(UUID subjectUuid, EnumMap<EquipmentSlot, ItemStack> slots) {
        Integer decoyId = decoyIdBySubjectUuid.get(subjectUuid);
        if (decoyId == null) {
            return;
        }
        Player player = plugin.getServer().getPlayer(subjectUuid);
        if (player == null || !player.isOnline()) {
            return;
        }
        PacketEvents.getAPI().getPlayerManager().sendPacketSilently(
            player, new WrapperPlayServerEntityEquipment(decoyId, toOrderedEquipmentList(slots))
        );
    }

    /**
     * Hotbar selection for players must use inventory held slot; {@link EntityEquipment#getItemInMainHand()} can lag
     * behind the selected stack for a tick.
     */
    private static org.bukkit.inventory.ItemStack mainHandBukkitStack(LivingEntity le, EntityEquipment be) {
        if (le instanceof Player p) {
            return p.getInventory().getItem(p.getInventory().getHeldItemSlot());
        }
        return be.getItemInMainHand();
    }

    private static List<Equipment> toOrderedEquipmentList(EnumMap<EquipmentSlot, ItemStack> slots) {
        List<Equipment> out = new ArrayList<>(EQUIPMENT_WRITE_ORDER.size());
        for (EquipmentSlot s : EQUIPMENT_WRITE_ORDER) {
            ItemStack it = slots.get(s);
            out.add(new Equipment(s, it == null ? ItemStack.EMPTY : it));
        }
        return out;
    }

    /**
     * Modern protocol (1.19+) uses a single clientbound add-entity packet for all types; the old
     * {@code SPAWN_LIVING_ENTITY} packet is not used for new clients. Sending {@link WrapperPlayServerSpawnLivingEntity}
     * replacements can be ignored, leaving the client with a {@code Player} entity tracker so metadata rewrites then
     * mismatch (e.g. index 16 byte vs boolean) and viewers see nothing.
     */
    private static PacketWrapper<?> buildMobSpawnReplacement(
        int entityId,
        UUID uuid,
        Vector3d position,
        float yaw,
        float pitch,
        EntityType bukkitMob,
        MobDisguiseOptions options
    ) {
        MobDisguiseOptions opts = options == null ? MobDisguiseOptions.DEFAULT : options;
        com.github.retrooper.packetevents.protocol.entity.type.EntityType peType =
            MobDisguiseEntityMapping.toPacketEntityType(bukkitMob);
        int spawnObjectData = spawnObjectDataField(bukkitMob, opts);
        WrapperPlayServerSpawnEntity se = new WrapperPlayServerSpawnEntity(
            entityId,
            Optional.of(uuid),
            peType,
            position,
            pitch,
            yaw,
            yaw,
            spawnObjectData,
            Optional.of(Vector3d.zero())
        );
        if (bukkitMob == EntityType.ENDER_DRAGON) {
            fixEnderDragonSpawnAngles(se);
        }
        return se;
    }

    private static int spawnObjectDataField(EntityType bukkitMob, MobDisguiseOptions o) {
        if (bukkitMob == EntityType.SLIME || bukkitMob == EntityType.MAGMA_CUBE) {
            return o.effectiveSlimeOrMagmaSize();
        }
        return 0;
    }

    private static ItemStack peItem(org.bukkit.inventory.ItemStack bukkit) {
        if (bukkit == null || bukkit.getType().isAir()) {
            return ItemStack.EMPTY;
        }
        try {
            return SpigotConversionUtil.fromBukkitItemStack(bukkit);
        } catch (Throwable ignored) {
            return ItemStack.EMPTY;
        }
    }

    private static void fixEnderDragonSpawnAngles(WrapperPlayServerSpawnEntity w) {
        fixEnderDragonYawPitch(w.getYaw(), w.getPitch(), w::setYaw, w::setPitch);
        w.setHeadYaw(wrapDegrees180(w.getHeadYaw() + 180f));
    }

    private static void fixEnderDragonLivingSpawnAngles(WrapperPlayServerSpawnLivingEntity w) {
        fixEnderDragonYawPitch(w.getYaw(), w.getPitch(), w::setYaw, w::setPitch);
        w.setHeadPitch(wrapDegrees180(w.getHeadPitch() + 180f));
    }

    private static void fixEnderDragonYawPitch(float yaw, float pitch, java.util.function.Consumer<Float> setYaw, java.util.function.Consumer<Float> setPitch) {
        setYaw.accept(wrapDegrees180(yaw + 180f));
        setPitch.accept(clampPitch(-pitch));
    }

    private static float wrapDegrees180(float deg) {
        float r = deg % 360f;
        if (r > 180f) {
            r -= 360f;
        }
        if (r < -180f) {
            r += 360f;
        }
        return r;
    }

    private static float clampPitch(float pitch) {
        return Math.max(-90f, Math.min(90f, pitch));
    }

    private EntityType bukkitMobType(int entityId) {
        UUID subjectUuid = disguisedEntityIds.get(entityId);
        EntityType bukkit = mobTypeByEntityUuid.get(subjectUuid);
        if (bukkit == null) {
            throw new IllegalStateException("No bukkit mob type for entity " + entityId);
        }
        return bukkit;
    }

    /**
     * Replaces entity-bound sounds (ambient, hurt, death) of a disguised entity with the disguise mob's
     * counterpart: {@code entity.<type>.<suffix>} where suffix is ambient/hurt/death based on the original sound.
     * Sounds from the real subject's sounds (e.g. player hurt) are played as the mob's.
     */
    private Sound mapDisguiseSound(Sound original, EntityType bukkitMob) {
        return mapDisguiseSound(original, bukkitMob, null);
    }

    /**
     * @param requiredPrefix when non-null, only sounds under this prefix (the real entity's own sounds) are remapped
     */
    private Sound mapDisguiseSound(Sound original, EntityType bukkitMob, String requiredPrefix) {
        String name = original.getSoundId().toString();
        if (name.startsWith("minecraft:")) {
            name = name.substring("minecraft:".length());
        }
        if (!name.startsWith("entity.")) {
            return null;
        }
        if (requiredPrefix != null && !name.startsWith(requiredPrefix + ".")) {
            return null;
        }
        String last = name.substring(name.lastIndexOf('.') + 1);
        String suffix = null;
        if (last.startsWith("hurt")) {
            suffix = "hurt";
        } else if (last.equals("death")) {
            suffix = "death";
        } else if (last.equals("ambient") || last.equals("say") || last.equals("idle")) {
            suffix = "ambient";
        }
        if (suffix == null) {
            return null;
        }
        String mappedKey = "entity." + bukkitMob.getKey().getKey() + "." + suffix;
        if (mappedKey.equals(name) || !soundExists(mappedKey)) {
            return null;
        }
        return new StaticSound(new ResourceLocation("minecraft", mappedKey), null);
    }

    private boolean soundExists(String key) {
        return soundExistsCache.computeIfAbsent(
            key,
            k -> Registry.SOUNDS.get(NamespacedKey.minecraft(k)) != null
        );
    }

    /**
     * Positional sounds (the vanilla path for entity hurt/death/ambient) carry no entity id, so the nearest disguised
     * entity whose real type produced the sound is looked up by position.
     */
    private Sound mapPositionalDisguiseSound(Sound original, Vector3i eighths) {
        Map<UUID, SoundAnchor> anchors = soundAnchors;
        if (anchors.isEmpty() || eighths == null) {
            return null;
        }
        double x = eighths.getX() / 8.0;
        double y = eighths.getY() / 8.0;
        double z = eighths.getZ() / 8.0;
        SoundAnchor best = null;
        double bestDist = POSITIONAL_SOUND_RADIUS_SQ;
        for (SoundAnchor a : anchors.values()) {
            double dx = a.x() - x;
            double dz = a.z() - z;
            // sounds originate at feet or eye height of the entity
            double dy = Math.max(0.0, Math.abs(a.y() + 1.0 - y) - 1.0);
            double d = dx * dx + dy * dy + dz * dz;
            if (d <= bestDist) {
                bestDist = d;
                best = a;
            }
        }
        return best == null ? null : mapDisguiseSound(original, best.disguise(), best.realPrefix());
    }

    private void snapshotSoundAnchors() {
        if (mobTypeByEntityUuid.isEmpty()) {
            if (!soundAnchors.isEmpty()) {
                soundAnchors = Map.of();
            }
            return;
        }
        Map<UUID, SoundAnchor> previous = soundAnchors;
        Map<UUID, SoundAnchor> next = new HashMap<>();
        for (Map.Entry<UUID, EntityType> e : mobTypeByEntityUuid.entrySet()) {
            Entity entity = plugin.getServer().getEntity(e.getKey());
            if (entity == null || !entity.isValid()) {
                // Dead entities are invalid, but their death sound may still be encoded after this tick: keep the
                // last known anchor until the disguise is detached or the entity is valid again.
                SoundAnchor last = previous.get(e.getKey());
                if (last != null) {
                    next.put(e.getKey(), last);
                }
                continue;
            }
            next.put(e.getKey(), soundAnchorOf(entity, e.getValue()));
        }
        soundAnchors = next;
    }

    private MobDisguiseOptions optionsForEntityId(int entityId) {
        UUID subjectUuid = disguisedEntityIds.get(entityId);
        if (subjectUuid == null) {
            return MobDisguiseOptions.DEFAULT;
        }
        return mobOptionsByEntityUuid.getOrDefault(subjectUuid, MobDisguiseOptions.DEFAULT);
    }

    private void syncEntityId(LivingEntity entity) {
        UUID sid = entity.getUniqueId();
        if (!mobTypeByEntityUuid.containsKey(sid)) {
            return;
        }
        disguisedEntityIds.entrySet().removeIf(e -> e.getValue().equals(sid));
        disguisedEntityIds.put(entity.getEntityId(), sid);
    }

    private void refreshEntityTrackers(LivingEntity subject) {
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!subject.isValid()) {
                return;
            }
            refreshEquipmentPeFromBukkit(subject);
            int eid = subject.getEntityId();
            for (Player viewer : subject.getWorld().getPlayers()) {
                if (viewer.getUniqueId().equals(subject.getUniqueId())) {
                    continue;
                }
                PacketEvents.getAPI().getPlayerManager().sendPacketSilently(viewer, new WrapperPlayServerDestroyEntities(eid));
            }
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> resendMobDisguiseToOtherViewers(subject), 2L);
        }, 1L);
    }

    /**
     * Destroys the client entity, waits, then forces a full
     * resync so rewritten spawn/metadata packets are observed (hide/show retriggers tracker pipeline on Paper).
     * Additionally sends the mob spawn replacement, metadata and equipment explicitly, because relying on the
     * re-track pipeline alone can leave viewers with no entity at all (player/entity vanishes completely).
     */
    private void resendMobDisguiseToOtherViewers(LivingEntity subject) {
        if (!subject.isValid()) {
            return;
        }
        UUID sid = subject.getUniqueId();
        EntityType bukkitMob = mobTypeByEntityUuid.get(sid);
        if (bukkitMob == null) {
            for (Player viewer : subject.getWorld().getPlayers()) {
                if (!viewer.getUniqueId().equals(sid)) {
                    viewer.hideEntity(plugin, subject);
                    viewer.showEntity(plugin, subject);
                }
            }
            return;
        }
        MobDisguiseOptions opts = mobOptionsByEntityUuid.getOrDefault(sid, MobDisguiseOptions.DEFAULT);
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
    private void sendExplicitMobDisguiseSpawn(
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
        PacketWrapper<?> spawn = buildMobSpawnReplacement(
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
            new ArrayList<>(disguiseMetadata(cv, subject.getUniqueId(), bukkitMob, opts))
        );

        PacketEvents.getAPI().getPlayerManager().sendPacketSilently(viewer, new WrapperPlayServerDestroyEntities(eid));
        for (PacketWrapper<?> prelude : playerModelPrelude(subject.getUniqueId())) {
            stamp(prelude, spawn.getServerVersion(), cv);
            PacketEvents.getAPI().getPlayerManager().sendPacketSilently(viewer, prelude);
        }
        PacketEvents.getAPI().getPlayerManager().sendPacketSilently(viewer, spawn);
        PacketEvents.getAPI().getPlayerManager().sendPacketSilently(viewer, metadata);
        for (PacketWrapper<?> postlude : playerModelPostlude(subject.getUniqueId(), eid)) {
            stamp(postlude, spawn.getServerVersion(), cv);
            PacketEvents.getAPI().getPlayerManager().sendPacketSilently(viewer, postlude);
        }

        EnumMap<EquipmentSlot, ItemStack> slots = equipmentPeByEntityUuid.get(subject.getUniqueId());
        if (slots != null && !slots.isEmpty()) {
            WrapperPlayServerEntityEquipment equipment = new WrapperPlayServerEntityEquipment(
                eid,
                toOrderedEquipmentList(slots)
            );
            PacketEvents.getAPI().getPlayerManager().sendPacketSilently(viewer, equipment);
        }
    }

    private record PlayerModel(SkinSnapshot skin, String shownName, PlayerDisguiseOptions options, String profileName) {
    }

    private static String profileNameOf(String shownName, PlayerDisguiseOptions options) {
        String name = options.displayName() != null
            ? PlainTextComponentSerializer.plainText().serialize(options.displayName())
            : shownName;
        if (name == null || name.isBlank()) {
            name = "Player";
        }
        return name.length() > 16 ? name.substring(0, 16) : name;
    }

    /** Team that hides the nameplate of one player model; the name stays within the 16 characters a team allows. */
    private static String playerModelTeam(UUID subjectUuid) {
        return "fd_pm_" + subjectUuid.toString().replace("-", "").substring(0, 10);
    }

    /**
     * Packets a viewer needs before the player-model spawn: an unlisted player-info entry carrying the skin (the
     * client takes the skin of a spawned player from the entry with the same UUID) and, when the nameplate is
     * hidden, the team that hides it. The entry stays on the client until {@link #removePlayerModelFromClients}.
     */
    private List<PacketWrapper<?>> playerModelPrelude(UUID subjectUuid) {
        PlayerModel model = subjectUuid == null ? null : playerModelByEntityUuid.get(subjectUuid);
        if (model == null) {
            return List.of();
        }
        List<TextureProperty> textures = new ArrayList<>();
        for (SkinProperty p : model.skin().getProperties()) {
            textures.add(new TextureProperty(p.getName(), p.getValue(), p.getSignature()));
        }
        UserProfile profile = new UserProfile(subjectUuid, model.profileName(), textures);
        List<PacketWrapper<?>> out = new ArrayList<>(3);
        out.add(new WrapperPlayServerPlayerInfoUpdate(
            EnumSet.of(
                WrapperPlayServerPlayerInfoUpdate.Action.ADD_PLAYER,
                WrapperPlayServerPlayerInfoUpdate.Action.UPDATE_LISTED
            ),
            new WrapperPlayServerPlayerInfoUpdate.PlayerInfo(profile, false, 0, GameMode.SURVIVAL, null, null)
        ));
        if (!model.options().isNametagVisible()) {
            String team = playerModelTeam(subjectUuid);
            // A viewer that already has the team (a re-sent disguise) would reject a second create.
            out.add(new WrapperPlayServerTeams(team, WrapperPlayServerTeams.TeamMode.REMOVE, Optional.empty(), List.of()));
            out.add(new WrapperPlayServerTeams(
                team,
                WrapperPlayServerTeams.TeamMode.CREATE,
                Optional.of(new WrapperPlayServerTeams.ScoreBoardTeamInfo(
                    Component.empty(),
                    Component.empty(),
                    Component.empty(),
                    WrapperPlayServerTeams.NameTagVisibility.NEVER,
                    WrapperPlayServerTeams.CollisionRule.NEVER,
                    NamedTextColor.WHITE,
                    WrapperPlayServerTeams.OptionData.NONE
                )),
                List.of(model.profileName())
            ));
        }
        return out;
    }

    /** Packets sent right after the player-model spawn: the scale, which is an attribute and not metadata. */
    private List<PacketWrapper<?>> playerModelPostlude(UUID subjectUuid, int entityId) {
        PlayerModel model = subjectUuid == null ? null : playerModelByEntityUuid.get(subjectUuid);
        if (model == null || model.options().effectiveSize() == 1.0) {
            return List.of();
        }
        return List.of(new WrapperPlayServerUpdateAttributes(
            entityId,
            List.of(new WrapperPlayServerUpdateAttributes.Property(Attributes.SCALE, model.options().effectiveSize(), List.of()))
        ));
    }

    private void removePlayerModelFromClients(UUID subjectUuid, PlayerModel model) {
        List<PacketWrapper<?>> packets = new ArrayList<>(2);
        packets.add(new WrapperPlayServerPlayerInfoRemove(subjectUuid));
        if (!model.options().isNametagVisible()) {
            packets.add(new WrapperPlayServerTeams(
                playerModelTeam(subjectUuid), WrapperPlayServerTeams.TeamMode.REMOVE, Optional.empty(), List.of()
            ));
        }
        for (Player viewer : plugin.getServer().getOnlinePlayers()) {
            for (PacketWrapper<?> packet : packets) {
                PacketEvents.getAPI().getPlayerManager().sendPacketSilently(viewer, packet);
            }
        }
    }

    private static void stamp(PacketWrapper<?> packet, ServerVersion serverVersion, ClientVersion clientVersion) {
        packet.setServerVersion(serverVersion);
        packet.setClientVersion(clientVersion);
    }

    /** Spawn/metadata of a disguised entity: the player model's own metadata, or the mob's synthetic metadata. */
    private List<EntityData<?>> disguiseMetadata(ClientVersion cv, UUID subjectUuid, EntityType type, MobDisguiseOptions opts) {
        PlayerModel model = type == EntityType.PLAYER ? playerModelByEntityUuid.get(subjectUuid) : null;
        return model != null
            ? MobDisguiseSyntheticMetadata.playerFragment(cv, model.options())
            : MobDisguiseSyntheticMetadata.fragment(cv, type, opts);
    }

    private List<EntityData<?>> disguiseMetadata(ClientVersion cv, int entityId) {
        return disguiseMetadata(cv, disguisedEntityIds.get(entityId), bukkitMobType(entityId), optionsForEntityId(entityId));
    }

    /**
     * Keep tab list and profile strip text as real usernames while the entity model is rewritten to a mob,
     * matching expected behaviour when {@code PaperPlayerAppearance} no longer pushes mob labels into the list name.
     * For player disguises, spoof the profile/display name so viewers see the disguise name in tab and overhead.
     */
    private boolean rewritePlayerInfoUpdateForMobSubjects(WrapperPlayServerPlayerInfoUpdate packet, UUID viewerUuid) {
        boolean modified = false;
        for (WrapperPlayServerPlayerInfoUpdate.PlayerInfo entry : packet.getEntries()) {
            UUID id = entry.getProfileId();
            UserProfile profile = entry.getGameProfile();
            if (id == null && profile != null) {
                id = profile.getUUID();
            }
            if (id == null) {
                continue;
            }
            if (mobTypeByEntityUuid.containsKey(id)) {
                Player subject = plugin.getServer().getPlayer(id);
                if (subject == null || !subject.isOnline()) {
                    continue;
                }
                String realName = subject.getName();
                entry.setDisplayName(Component.text(realName));
                if (profile != null) {
                    profile.setName(realName);
                }
                modified = true;
            } else if (viewerUuid != null && !viewerUuid.equals(id)) {
                String spoofed = spoofedNameByPlayerUuid.get(id);
                if (spoofed == null) {
                    continue;
                }
                entry.setDisplayName(Component.text(spoofed));
                if (profile != null) {
                    profile.setName(spoofed.length() > 16 ? spoofed.substring(0, 16) : spoofed);
                }
                modified = true;
            }
        }
        return modified;
    }

    private boolean rewriteLegacyPlayerInfoForMobSubjects(WrapperPlayServerPlayerInfo packet, UUID viewerUuid) {
        boolean modified = false;
        for (WrapperPlayServerPlayerInfo.PlayerData data : packet.getPlayerDataList()) {
            UserProfile profile = data.getUserProfile();
            if (profile == null) {
                profile = data.getUser();
            }
            if (profile == null) {
                continue;
            }
            UUID id = profile.getUUID();
            if (mobTypeByEntityUuid.containsKey(id)) {
                Player subject = plugin.getServer().getPlayer(id);
                if (subject == null || !subject.isOnline()) {
                    continue;
                }
                String realName = subject.getName();
                profile.setName(realName);
                data.setDisplayName(Component.text(realName));
                modified = true;
            } else if (viewerUuid != null && !viewerUuid.equals(id)) {
                String spoofed = spoofedNameByPlayerUuid.get(id);
                if (spoofed == null) {
                    continue;
                }
                profile.setName(spoofed.length() > 16 ? spoofed.substring(0, 16) : spoofed);
                data.setDisplayName(Component.text(spoofed));
                modified = true;
            }
        }
        return modified;
    }

}
