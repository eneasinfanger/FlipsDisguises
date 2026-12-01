package ch.eneas.flipsdisguises.disguise.adapter.packet;

import ch.eneas.PluginMain;
import ch.eneas.flips.loader.api.Inject;
import ch.eneas.flips.loader.api.Injectable;
import ch.eneas.flipsdisguises.disguise.domain.MobDisguiseOptions;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.protocol.player.EquipmentSlot;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerTeams;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityEquipment;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityHeadLook;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityTeleport;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDestroyEntities;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerPosition;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerPositionAndRotation;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerRotation;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The client-side-only mob a disguised player sees in third person, plus everything that keeps it in step with the
 * real player (position, equipment, invisibility of the real model).
 */
@Injectable
public final class SelfDecoyManager {

    private final PluginMain plugin;
    private final DisguiseRegistry registry;

    @Inject
    public SelfDecoyManager(PluginMain plugin, DisguiseRegistry registry) {
        this.plugin = plugin;
        this.registry = registry;
    }

    /**
     * The decoy only exists on the subject's client, so interact/attack packets aimed at its id are
     * meaningless server-side (unknown entity). Drop them so no other packet listener/plugin sees a
     * phantom entity id. Note: the vanilla client will not offer block break/place while the crosshair
     * rests on the decoy's hitbox — that ray trace happens fully client-side and cannot be disabled
     * for a mob entity; use the {@code selfDecoy} option to turn the decoy off if that is a problem.
     */
    void swallowSelfDecoyInteraction(PacketReceiveEvent event) {
        if (event.getPacketType() != PacketType.Play.Client.INTERACT_ENTITY) {
            return;
        }
        UUID subjectUuid = event.getUser().getUUID();
        Integer decoyId = registry.decoyIdOf(subjectUuid);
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
    void mirrorSelfDecoyOnMovement(PacketReceiveEvent event) {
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
        Integer decoyId = registry.decoyIdOf(subjectUuid);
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
        EntityType bukkitMob = registry.typeOf(subjectUuid);
        WrapperPlayServerEntityTeleport teleport = new WrapperPlayServerEntityTeleport(
            decoyId, new Vector3d(x, y, z), yv, pv, onGround
        );
        if (bukkitMob == EntityType.ENDER_DRAGON) {
            DragonAngles.fixEnderDragonYawPitch(teleport.getYaw(), teleport.getPitch(), teleport::setYaw, teleport::setPitch);
        }
        User user = event.getUser();
        user.sendPacketSilently(teleport);
        float headYaw = bukkitMob == EntityType.ENDER_DRAGON ? DragonAngles.wrapDegrees180(yv + 180f) : yv;
        user.sendPacketSilently(new WrapperPlayServerEntityHeadLook(decoyId, headYaw));
    }

    /**
     * Spawns a client-side-only mob at the subject's position, visible only to the subject, so they see their
     * own disguise in third person. Never registered in the registry's entity-id map; the high random id keeps
     * it clear of the server's entity id counter.
     */
    void spawnSelfDecoy(LivingEntity subject) {
        if (!(subject instanceof Player player) || !subject.isValid()) {
            return;
        }
        UUID sid = subject.getUniqueId();
        EntityType bukkitMob = registry.typeOf(sid);
        if (bukkitMob == null) {
            return;
        }
        MobDisguiseOptions opts = registry.optionsOf(sid);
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
            || registry.hasEntityId(decoyId)
            || registry.isDecoyId(decoyId));
        UUID decoyUuid = UUID.randomUUID();
        registry.putDecoy(sid, new DisguiseRegistry.Decoy(decoyId, decoyUuid));

        Vector3d pos = new Vector3d(subject.getX(), subject.getY(), subject.getZ());
        PacketWrapper<?> spawn = DisguisePackets.buildMobSpawnReplacement(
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
        Map<EquipmentSlot, ItemStack> slots = registry.equipmentOf(sid);
        if (slots != null && !slots.isEmpty()) {
            PacketEvents.getAPI().getPlayerManager().sendPacketSilently(
                player, new WrapperPlayServerEntityEquipment(decoyId, EquipmentTracker.toOrderedEquipmentList(slots))
            );
        }
        sendSelfInvisibility(player, true);
        sendSelfDecoyTeam(player, decoyUuid, true);
    }

    void destroySelfDecoy(UUID subjectUuid) {
        DisguiseRegistry.Decoy decoy = registry.removeDecoy(subjectUuid);
        Integer decoyId = decoy == null ? null : decoy.entityId();
        UUID decoyUuid = decoy == null ? null : decoy.uuid();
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
    static void forceSelfInvisible(WrapperPlayServerEntityMetadata w) {
        SelfDecoyManager.forceSelfInvisible(w.getEntityMetadata());
    }

    static void forceSelfInvisible(List<EntityData<?>> data) {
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
    static int realSharedFlags(Player subject) {
        return (subject.getFireTicks() > 0 ? 0x01 : 0)
            | (subject.isSneaking() ? 0x02 : 0)
            | (subject.isSprinting() ? 0x08 : 0)
            | (subject.isSwimming() ? 0x10 : 0)
            | (subject.isGlowing() ? 0x40 : 0)
            | (subject.isGliding() ? 0x80 : 0);
    }

    void sendSelfInvisibility(Player subject, boolean invisible) {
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
    void sendSelfDecoyTeam(Player subject, UUID decoyUuid, boolean create) {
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

    /** The decoy only exists client-side, so it gets no vanilla equipment broadcasts and must be updated by hand. */
    void syncDecoyEquipment(UUID subjectUuid, Map<EquipmentSlot, ItemStack> slots) {
        Integer decoyId = registry.decoyIdOf(subjectUuid);
        if (decoyId == null) {
            return;
        }
        Player player = plugin.getServer().getPlayer(subjectUuid);
        if (player == null || !player.isOnline()) {
            return;
        }
        PacketEvents.getAPI().getPlayerManager().sendPacketSilently(
            player, new WrapperPlayServerEntityEquipment(decoyId, EquipmentTracker.toOrderedEquipmentList(slots))
        );
    }

}
