package ch.eneas.flipsdisguises.disguise.adapter.packet;

import ch.eneas.PluginMain;
import ch.eneas.flipsdisguises.plugin.SyncTaskRunner;
import ch.eneas.flips.loader.api.Inject;
import ch.eneas.flips.loader.api.Injectable;
import ch.eneas.flipsdisguises.disguise.domain.MobDisguiseOptions;
import ch.eneas.flipsdisguises.disguise.domain.PlayerDisguiseOptions;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.exception.PacketProcessException;
import com.github.retrooper.packetevents.netty.buffer.ByteBufHelper;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.ConnectionState;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.protocol.player.UserProfile;
import com.github.retrooper.packetevents.protocol.entity.EntityPositionData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.protocol.sound.Sound;
import com.github.retrooper.packetevents.protocol.player.EquipmentSlot;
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
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfo;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoUpdate;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnLivingEntity;
import com.github.retrooper.packetevents.util.EventCreationUtil;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnPlayer;
import net.kyori.adventure.text.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/** Rewrites outgoing packets so a disguised entity appears as its disguise to every observer. */
@Injectable
public final class OutboundPacketRewriter {

    private static final Logger LOG = LoggerFactory.getLogger(OutboundPacketRewriter.class);

    private final PluginMain plugin;
    private final SyncTaskRunner syncTasks;
    private final DisguiseRegistry registry;
    private final DisguiseSounds sounds;
    private final EquipmentTracker equipment;
    private final PlayerModelPackets playerModels;
    private final DisguisePackets packets;
    private final Map<PacketTypeCommon, Consumer<PacketSendEvent>> handlers;

    @Inject
    public OutboundPacketRewriter(
        PluginMain plugin,
        SyncTaskRunner syncTasks,
        DisguiseRegistry registry,
        DisguiseSounds sounds,
        EquipmentTracker equipment,
        PlayerModelPackets playerModels,
        DisguisePackets packets
    ) {
        this.plugin = plugin;
        this.syncTasks = syncTasks;
        this.registry = registry;
        this.sounds = sounds;
        this.equipment = equipment;
        this.playerModels = playerModels;
        this.packets = packets;
        this.handlers = createHandlers();
    }
    public void onPacketSend(PacketSendEvent event) {
        if (event.getConnectionState() != ConnectionState.PLAY) {
            return;
        }
        if (MobDisguisePacketTrace.enabled(plugin) && MobDisguisePacketTrace.allPlayTraffic(plugin)) {
            MobDisguisePacketTrace.logServerOutbound(LOG, plugin, event, "");
        }
        Consumer<PacketSendEvent> handler = handlers.get(event.getPacketType());
        if (handler != null) {
            handler.accept(event);
        }
    }

    private Map<PacketTypeCommon, Consumer<PacketSendEvent>> createHandlers() {
        return Map.ofEntries(
            Map.entry(PacketType.Play.Server.BUNDLE, this::onBundle),
            Map.entry(PacketType.Play.Server.PLAYER_INFO_UPDATE, this::onPlayerInfoUpdate),
            Map.entry(PacketType.Play.Server.PLAYER_INFO, this::onPlayerInfo),
            Map.entry(PacketType.Play.Server.SPAWN_PLAYER, this::onSpawnPlayer),
            Map.entry(PacketType.Play.Server.SPAWN_ENTITY, this::onSpawnEntity),
            Map.entry(PacketType.Play.Server.SPAWN_LIVING_ENTITY, this::onSpawnLivingEntity),
            Map.entry(PacketType.Play.Server.ENTITY_METADATA, this::onEntityMetadata),
            Map.entry(PacketType.Play.Server.ENTITY_EQUIPMENT, this::onEntityEquipment),
            Map.entry(PacketType.Play.Server.SOUND_EFFECT, this::onSoundEffect),
            Map.entry(PacketType.Play.Server.ENTITY_SOUND_EFFECT, this::onEntitySoundEffect),
            Map.entry(PacketType.Play.Server.ENTITY_TELEPORT, this::onEntityTeleport),
            Map.entry(PacketType.Play.Server.ENTITY_ROTATION, this::onEntityRotation),
            Map.entry(PacketType.Play.Server.ENTITY_HEAD_LOOK, this::onEntityHeadLook),
            Map.entry(PacketType.Play.Server.ENTITY_RELATIVE_MOVE_AND_ROTATION, this::onEntityRelativeMoveAndRotation),
            Map.entry(PacketType.Play.Server.ENTITY_POSITION_SYNC, this::onEntityPositionSync)
        );
    }

    private void onBundle(PacketSendEvent event) {
        handleBundleMobDisguise(event);
    }

    private void onPlayerInfoUpdate(PacketSendEvent event) {
        WrapperPlayServerPlayerInfoUpdate tab = new WrapperPlayServerPlayerInfoUpdate(event);
        if (rewritePlayerInfoUpdateForMobSubjects(tab, event.getUser().getUUID())) {
            event.markForReEncode(true);
            MobDisguisePacketTrace.logServerOutbound(LOG, plugin, event, "disguise: PLAYER_INFO_UPDATE name rewrite");
        }
        return;
    }

    private void onPlayerInfo(PacketSendEvent event) {
        WrapperPlayServerPlayerInfo tab = new WrapperPlayServerPlayerInfo(event);
        if (rewriteLegacyPlayerInfoForMobSubjects(tab, event.getUser().getUUID())) {
            event.markForReEncode(true);
            MobDisguisePacketTrace.logServerOutbound(LOG, plugin, event, "disguise: PLAYER_INFO name rewrite");
        }
        return;
    }

    private void onSpawnPlayer(PacketSendEvent event) {
        WrapperPlayServerSpawnPlayer w = new WrapperPlayServerSpawnPlayer(event);
        if (rewriteIfDisguised(w.getEntityId())) {
            if (isOutgoingToDisguisedSubjectSelf(event, w.getEntityId())) {
                return;
            }
            int eid = w.getEntityId();
            EntityType bukkitMob = registry.requireTypeOfEntity(eid);
            UUID uuid = w.getUUID();
            Vector3d p = w.getPosition();
            Vector3d pos = new Vector3d(p.getX(), p.getY(), p.getZ());
            float yaw = w.getYaw();
            float pitch = w.getPitch();
            User user = event.getUser();
            ServerVersion serverVersion = event.getServerVersion();
            MobDisguiseOptions disguiseOpts = registry.optionsOfEntity(eid);
            PacketWrapper<?> replacement = DisguisePackets.buildMobSpawnReplacement(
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

    private void onSpawnEntity(PacketSendEvent event) {
        WrapperPlayServerSpawnEntity w = new WrapperPlayServerSpawnEntity(event);
        if (rewriteIfDisguised(w.getEntityId())) {
            if (isOutgoingToDisguisedSubjectSelf(event, w.getEntityId())) {
                return;
            }
            int eid = w.getEntityId();
            EntityType bukkitMob = registry.requireTypeOfEntity(eid);
            UUID subjectUuid = registry.subjectOf(eid);
            UUID uuid = w.getUUID().orElse(subjectUuid);
            Vector3d p = w.getPosition();
            Vector3d pos = new Vector3d(p.getX(), p.getY(), p.getZ());
            float yaw = w.getYaw();
            float pitch = w.getPitch();
            User user = event.getUser();
            ServerVersion serverVersion = event.getServerVersion();
            MobDisguiseOptions disguiseOpts = registry.optionsOfEntity(eid);
            PacketWrapper<?> replacement = DisguisePackets.buildMobSpawnReplacement(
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

    private void onSpawnLivingEntity(PacketSendEvent event) {
        WrapperPlayServerSpawnLivingEntity w = new WrapperPlayServerSpawnLivingEntity(event);
        if (rewriteIfDisguised(w.getEntityId())) {
            if (isOutgoingToDisguisedSubjectSelf(event, w.getEntityId())) {
                return;
            }
            EntityType bukkitMob = registry.requireTypeOfEntity(w.getEntityId());
            w.setEntityType(MobDisguiseEntityMapping.toPacketEntityType(bukkitMob));
            ClientVersion cv = event.getUser().getClientVersion();
            w.setEntityMetadata(new ArrayList<>(
                packets.disguiseMetadata(cv, w.getEntityId())
            ));
            if (bukkitMob == EntityType.ENDER_DRAGON) {
                DragonAngles.fixEnderDragonLivingSpawnAngles(w);
            }
            event.markForReEncode(true);
        }
        return;
    }

    private void onEntityMetadata(PacketSendEvent event) {
        WrapperPlayServerEntityMetadata w = new WrapperPlayServerEntityMetadata(event);
        if (rewriteIfDisguised(w.getEntityId())) {
            int eid = w.getEntityId();
            if (isOutgoingToDisguisedSubjectSelf(event, eid)) {
                SelfDecoyManager.forceSelfInvisible(w);
                event.markForReEncode(true);
                return;
            }
            EntityType bukkitMob = registry.requireTypeOfEntity(eid);
            ClientVersion cv = event.getUser().getClientVersion();
            w.setEntityMetadata(new ArrayList<>(
                packets.disguiseMetadata(cv, eid)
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
        UUID skinnedPlayer = registry.appearanceSubjectOf(w.getEntityId());
        PlayerDisguiseOptions appearance = skinnedPlayer == null ? null : registry.appearanceOf(skinnedPlayer);
        if (appearance != null && !skinnedPlayer.equals(event.getUser().getUUID())) {
            List<EntityData<?>> patched = MobDisguiseSyntheticMetadata.patchPlayerMetadata(w.getEntityMetadata(), appearance);
            if (patched != null) {
                w.setEntityMetadata(patched);
                event.markForReEncode(true);
            }
        }
        return;
    }

    private void onEntityEquipment(PacketSendEvent event) {
        WrapperPlayServerEntityEquipment w = new WrapperPlayServerEntityEquipment(event);
        if (rewriteIfDisguised(w.getEntityId())) {
            int eidEq = w.getEntityId();
            if (isOutgoingToDisguisedSubjectSelf(event, eidEq)) {
                UUID selfUuid = registry.subjectOf(eidEq);
                Map<EquipmentSlot, ItemStack> selfSlots = registry.mergeEquipment(selfUuid, w.getEquipment());
                // Self equipment is passed through untouched: the client needs its real chestplate to
                // keep gliding with an elytra (an empty chest slot makes it cancel the glide every tick).
                Integer decoyId = registry.decoyIdOf(selfUuid);
                Player selfPlayer = event.getPlayer();
                if (decoyId != null && selfPlayer != null) {
                    PacketEvents.getAPI().getPlayerManager().sendPacketSilently(
                        selfPlayer,
                        new WrapperPlayServerEntityEquipment(decoyId, EquipmentTracker.toOrderedEquipmentList(selfSlots))
                    );
                }
                return;
            }
            UUID subjectUuid = registry.subjectOf(eidEq);
            Map<EquipmentSlot, ItemStack> slots = registry.equipmentOf(subjectUuid);
            if (slots == null || slots.isEmpty()) {
                syncTasks.runSync(() -> {
                    LivingEntity le = resolveDisguisedLivingOnMain(w.getEntityId());
                    if (le != null && le.isValid()) {
                        equipment.refreshEquipmentPeFromBukkit(le);
                    }
                });
                return;
            } else {
                slots = registry.mergeEquipment(subjectUuid, w.getEquipment());
                w.setEquipment(EquipmentTracker.toOrderedEquipmentList(slots));
                event.markForReEncode(true);
            }
        }
        return;
    }

    private void onSoundEffect(PacketSendEvent event) {
        WrapperPlayServerSoundEffect w = new WrapperPlayServerSoundEffect(event);
        Sound mapped = sounds.mapPositionalDisguiseSound(w.getSound(), w.getEffectPosition());
        if (mapped != null) {
            w.setSound(mapped);
            event.markForReEncode(true);
        }
        return;
    }

    private void onEntitySoundEffect(PacketSendEvent event) {
        WrapperPlayServerEntitySoundEffect w = new WrapperPlayServerEntitySoundEffect(event);
        if (rewriteIfDisguised(w.getEntityId())) {
            Sound mapped = sounds.mapDisguiseSound(w.getSound(), registry.requireTypeOfEntity(w.getEntityId()));
            if (mapped != null) {
                w.setSound(mapped);
                event.markForReEncode(true);
            }
        }
        return;
    }

    private void onEntityTeleport(PacketSendEvent event) {
        WrapperPlayServerEntityTeleport w = new WrapperPlayServerEntityTeleport(event);
        if (rewriteIfDisguised(w.getEntityId()) && isEnderDragon(w.getEntityId())) {
            DragonAngles.fixEnderDragonYawPitch(w.getYaw(), w.getPitch(), w::setYaw, w::setPitch);
            event.markForReEncode(true);
        }
        return;
    }

    private void onEntityRotation(PacketSendEvent event) {
        WrapperPlayServerEntityRotation w = new WrapperPlayServerEntityRotation(event);
        if (rewriteIfDisguised(w.getEntityId()) && isEnderDragon(w.getEntityId())) {
            DragonAngles.fixEnderDragonYawPitch(w.getYaw(), w.getPitch(), w::setYaw, w::setPitch);
            event.markForReEncode(true);
        }
        return;
    }

    private void onEntityHeadLook(PacketSendEvent event) {
        WrapperPlayServerEntityHeadLook w = new WrapperPlayServerEntityHeadLook(event);
        if (rewriteIfDisguised(w.getEntityId()) && isEnderDragon(w.getEntityId())) {
            w.setHeadYaw(DragonAngles.wrapDegrees180(w.getHeadYaw() + 180f));
            event.markForReEncode(true);
        }
        return;
    }

    private void onEntityRelativeMoveAndRotation(PacketSendEvent event) {
        WrapperPlayServerEntityRelativeMoveAndRotation w = new WrapperPlayServerEntityRelativeMoveAndRotation(event);
        if (rewriteIfDisguised(w.getEntityId()) && isEnderDragon(w.getEntityId())) {
            DragonAngles.fixEnderDragonYawPitch(w.getYaw(), w.getPitch(), w::setYaw, w::setPitch);
            event.markForReEncode(true);
        }
        return;
    }

    private void onEntityPositionSync(PacketSendEvent event) {
        WrapperPlayServerEntityPositionSync w = new WrapperPlayServerEntityPositionSync(event);
        if (rewriteIfDisguised(w.getId()) && isEnderDragon(w.getId())) {
            EntityPositionData v = w.getValues();
            DragonAngles.fixEnderDragonYawPitch(v.getYaw(), v.getPitch(), v::setYaw, v::setPitch);
            event.markForReEncode(true);
        }
    }


    boolean rewriteIfDisguised(int entityId) {
        UUID subjectUuid = registry.subjectOf(entityId);
        if (subjectUuid == null) {
            return false;
        }
        return registry.typeOf(subjectUuid) != null;
    }

    /**
     * The local client always keeps its own connection entity as a {@code Player}. Rewriting that entity to mob
     * metadata/spawn would mismatch indices; sending {@code remove_entities} for the real player id breaks the
     * connection. Skip all disguised-entity rewrites for packets addressed to the disguised subject themselves.
     */
    boolean isOutgoingToDisguisedSubjectSelf(PacketSendEvent event, int entityId) {
        UUID subjectUuid = registry.subjectOf(entityId);
        return subjectUuid != null && event.getUser().getUUID().equals(subjectUuid);
    }

    /**
     * Delivers via {@code sendPacketSilently(observer, packet)} after
     * the send pipeline, so the replacement is not re-entrant with the encoder. Falls back to {@link User} when there
     * is no Bukkit {@link Player} (e.g. non-player pipeline).
     */
    void sendReplacementAfterPipeline(PacketSendEvent event, PacketWrapper<?> replacement) {
        UUID spawnedUuid = replacement instanceof WrapperPlayServerSpawnEntity se ? se.getUUID().orElse(null) : null;
        int spawnedId = replacement instanceof WrapperPlayServerSpawnEntity se ? se.getEntityId() : -1;
        event.getPostTasks().add(() -> {
            for (PacketWrapper<?> prelude : playerModels.playerModelPrelude(spawnedUuid)) {
                DisguisePackets.stamp(prelude, event.getServerVersion(), event.getUser().getClientVersion());
                sendSilentlyToObserver(event, prelude);
            }
            sendSilentlyToObserver(event, replacement);
            for (PacketWrapper<?> postlude : playerModels.playerModelPostlude(spawnedUuid, spawnedId)) {
                DisguisePackets.stamp(postlude, event.getServerVersion(), event.getUser().getClientVersion());
                sendSilentlyToObserver(event, postlude);
            }
        });
    }

    /** Adds {@code replacement} to a bundle's output, with the player-model packets it depends on around it. */
    void addSpawnReplacement(List<Object> outPackets, PacketSendEvent event, PacketWrapper<?> replacement) {
        UUID spawnedUuid = replacement instanceof WrapperPlayServerSpawnEntity se ? se.getUUID().orElse(null) : null;
        int spawnedId = replacement instanceof WrapperPlayServerSpawnEntity se ? se.getEntityId() : -1;
        ClientVersion cv = event.getUser().getClientVersion();
        for (PacketWrapper<?> prelude : playerModels.playerModelPrelude(spawnedUuid)) {
            DisguisePackets.stamp(prelude, event.getServerVersion(), cv);
            outPackets.add(prelude);
        }
        outPackets.add(replacement);
        for (PacketWrapper<?> postlude : playerModels.playerModelPostlude(spawnedUuid, spawnedId)) {
            DisguisePackets.stamp(postlude, event.getServerVersion(), cv);
            outPackets.add(postlude);
        }
    }

    /**
     * Never pass a Bukkit {@link Player} into {@code ProtocolManager#getUser} — it expects a Netty channel.
     */
    void sendSilentlyToObserver(PacketSendEvent event, Object packetOrBuffer) {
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
    boolean handleBundleMobDisguise(PacketSendEvent event) {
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
                            SelfDecoyManager.forceSelfInvisible(w.getEntityMetadata());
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
                            EntityType bukkitMob = registry.requireTypeOfEntity(eid);
                            Vector3d p = w.getPosition();
                            Vector3d pos = new Vector3d(p.getX(), p.getY(), p.getZ());
                            MobDisguiseOptions disguiseOpts = registry.optionsOfEntity(eid);
                            PacketWrapper<?> replacement = DisguisePackets.buildMobSpawnReplacement(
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
                            EntityType bukkitMob = registry.requireTypeOfEntity(eid);
                            UUID subjectUuid = registry.subjectOf(eid);
                            UUID uuid = w.getUUID().orElse(subjectUuid);
                            Vector3d p = w.getPosition();
                            Vector3d pos = new Vector3d(p.getX(), p.getY(), p.getZ());
                            MobDisguiseOptions disguiseOpts = registry.optionsOfEntity(eid);
                            PacketWrapper<?> replacement = DisguisePackets.buildMobSpawnReplacement(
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
                            EntityType bukkitMob = registry.requireTypeOfEntity(w.getEntityId());
                            w.setEntityType(MobDisguiseEntityMapping.toPacketEntityType(bukkitMob));
                            ClientVersion cv = event.getUser().getClientVersion();
                            w.setEntityMetadata(new ArrayList<>(
                                packets.disguiseMetadata(cv, w.getEntityId())
                            ));
                            if (bukkitMob == EntityType.ENDER_DRAGON) {
                                DragonAngles.fixEnderDragonLivingSpawnAngles(w);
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
                            SelfDecoyManager.forceSelfInvisible(w);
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
                            EntityType bukkitMobMeta = registry.requireTypeOfEntity(eidMeta);
                            ClientVersion cvMeta = event.getUser().getClientVersion();
                            WrapperPlayServerEntityMetadata metaOut = new WrapperPlayServerEntityMetadata(
                                eidMeta,
                                new ArrayList<>(packets.disguiseMetadata(cvMeta, eidMeta))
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
                        UUID selfUuid = registry.subjectOf(eidEq);
                        Map<EquipmentSlot, ItemStack> selfSlots = registry.mergeEquipment(selfUuid, w.getEquipment());
                        // Self equipment passes through untouched (the client needs its real elytra to glide).
                        WrapperPlayServerEntityEquipment eqOut = new WrapperPlayServerEntityEquipment(
                            eidEq, w.getEquipment()
                        );
                        eqOut.setServerVersion(event.getServerVersion());
                        eqOut.setClientVersion(event.getUser().getClientVersion());
                        outPackets.add(eqOut);
                        Integer decoyId = registry.decoyIdOf(selfUuid);
                        Player selfPlayer = event.getPlayer();
                        if (decoyId != null && selfPlayer != null) {
                            WrapperPlayServerEntityEquipment decoyEq = new WrapperPlayServerEntityEquipment(
                                decoyId,
                                EquipmentTracker.toOrderedEquipmentList(selfSlots)
                            );
                            decoyEq.setServerVersion(event.getServerVersion());
                            decoyEq.setClientVersion(event.getUser().getClientVersion());
                            outPackets.add(decoyEq);
                        }
                    } else if (rewriteIfDisguised(eidEq)) {
                        UUID subjectUuidEq = registry.subjectOf(eidEq);
                        Map<EquipmentSlot, ItemStack> slotsEq = registry.equipmentOf(subjectUuidEq);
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
                            slotsEq = registry.mergeEquipment(subjectUuidEq, w.getEquipment());
                            WrapperPlayServerEntityEquipment eqOut = new WrapperPlayServerEntityEquipment(
                                eidEq,
                                EquipmentTracker.toOrderedEquipmentList(slotsEq)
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
                    Sound mapped = sounds.mapPositionalDisguiseSound(w.getSound(), w.getEffectPosition());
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
                        Sound mapped = sounds.mapDisguiseSound(w.getSound(), registry.requireTypeOfEntity(w.getEntityId()));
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

    boolean isEnderDragon(int entityId) {
        UUID sid = registry.subjectOf(entityId);
        return sid != null && registry.typeOf(sid) == EntityType.ENDER_DRAGON;
    }

    LivingEntity resolveDisguisedLivingOnMain(int entityId) {
        if (!plugin.getServer().isPrimaryThread()) {
            return null;
        }
        UUID subjectUuid = registry.subjectOf(entityId);
        if (subjectUuid == null) {
            return null;
        }
        for (World w : plugin.getServer().getWorlds()) {
            Entity e = w.getEntity(subjectUuid);
            if (e instanceof LivingEntity le) {
                return le;
            }
        }
        return null;
    }

    /**
     * Keep tab list and profile strip text as real usernames while the entity model is rewritten to a mob,
     * matching expected behaviour when {@code PaperPlayerAppearance} no longer pushes mob labels into the list name.
     * For player disguises, spoof the profile/display name so viewers see the disguise name in tab and overhead.
     */
    boolean rewritePlayerInfoUpdateForMobSubjects(WrapperPlayServerPlayerInfoUpdate packet, UUID viewerUuid) {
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
            if (registry.isDisguised(id)) {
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
                String spoofed = registry.spoofedNameOf(id);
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

    boolean rewriteLegacyPlayerInfoForMobSubjects(WrapperPlayServerPlayerInfo packet, UUID viewerUuid) {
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
            if (registry.isDisguised(id)) {
                Player subject = plugin.getServer().getPlayer(id);
                if (subject == null || !subject.isOnline()) {
                    continue;
                }
                String realName = subject.getName();
                profile.setName(realName);
                data.setDisplayName(Component.text(realName));
                modified = true;
            } else if (viewerUuid != null && !viewerUuid.equals(id)) {
                String spoofed = registry.spoofedNameOf(id);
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
