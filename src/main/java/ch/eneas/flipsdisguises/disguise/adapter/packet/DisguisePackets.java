package ch.eneas.flipsdisguises.disguise.adapter.packet;

import ch.eneas.flipsdisguises.disguise.adapter.packet.DisguiseRegistry.PlayerModel;
import ch.eneas.flips.loader.api.Inject;
import ch.eneas.flips.loader.api.Injectable;
import ch.eneas.flipsdisguises.disguise.domain.MobDisguiseOptions;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnLivingEntity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Builders for the packets that make an entity look like its disguise (spawn, metadata). */
@Injectable
public final class DisguisePackets {

    private final DisguiseRegistry registry;

    @Inject
    public DisguisePackets(DisguiseRegistry registry) {
        this.registry = registry;
    }

    /**
     * Modern protocol (1.19+) uses a single clientbound add-entity packet for all types; the old
     * {@code SPAWN_LIVING_ENTITY} packet is not used for new clients. Sending {@link WrapperPlayServerSpawnLivingEntity}
     * replacements can be ignored, leaving the client with a {@code Player} entity tracker so metadata rewrites then
     * mismatch (e.g. index 16 byte vs boolean) and viewers see nothing.
     */
    static PacketWrapper<?> buildMobSpawnReplacement(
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
        int spawnObjectData = DisguisePackets.spawnObjectDataField(bukkitMob, opts);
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
            DragonAngles.fixEnderDragonSpawnAngles(se);
        }
        return se;
    }

    static int spawnObjectDataField(EntityType bukkitMob, MobDisguiseOptions o) {
        if (bukkitMob == EntityType.SLIME || bukkitMob == EntityType.MAGMA_CUBE) {
            return o.effectiveSlimeOrMagmaSize();
        }
        return 0;
    }

    static void stamp(PacketWrapper<?> packet, ServerVersion serverVersion, ClientVersion clientVersion) {
        packet.setServerVersion(serverVersion);
        packet.setClientVersion(clientVersion);
    }

    /** Spawn/metadata of a disguised entity: the player model's own metadata, or the mob's synthetic metadata. */
    List<EntityData<?>> disguiseMetadata(ClientVersion cv, UUID subjectUuid, EntityType type, MobDisguiseOptions opts) {
        PlayerModel model = type == EntityType.PLAYER ? registry.modelOf(subjectUuid) : null;
        return model != null
            ? MobDisguiseSyntheticMetadata.playerFragment(cv, model.options())
            : MobDisguiseSyntheticMetadata.fragment(cv, type, opts);
    }

    List<EntityData<?>> disguiseMetadata(ClientVersion cv, int entityId) {
        return disguiseMetadata(cv, registry.subjectOf(entityId), registry.requireTypeOfEntity(entityId), registry.optionsOfEntity(entityId));
    }

}
