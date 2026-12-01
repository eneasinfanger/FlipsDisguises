package ch.eneas.flipsdisguises.disguise.adapter.packet;

import ch.eneas.PluginMain;
import ch.eneas.flipsdisguises.disguise.adapter.packet.DisguiseRegistry.PlayerModel;
import ch.eneas.flips.loader.api.Inject;
import ch.eneas.flips.loader.api.Injectable;
import ch.eneas.flipsdisguises.disguise.domain.PlayerDisguiseOptions;
import ch.eneas.flipsdisguises.disguise.domain.SkinProperty;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.player.UserProfile;
import com.github.retrooper.packetevents.protocol.player.GameMode;
import com.github.retrooper.packetevents.protocol.player.TextureProperty;
import com.github.retrooper.packetevents.protocol.attribute.Attributes;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoRemove;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerUpdateAttributes;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerTeams;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoUpdate;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Packets that give a player-model disguise its skin, nameplate team and scale on the viewers' clients. */
@Injectable
public final class PlayerModelPackets {

    private final PluginMain plugin;
    private final DisguiseRegistry registry;

    @Inject
    public PlayerModelPackets(PluginMain plugin, DisguiseRegistry registry) {
        this.plugin = plugin;
        this.registry = registry;
    }

    static String profileNameOf(String shownName, PlayerDisguiseOptions options) {
        String name = options.displayName() != null
            ? PlainTextComponentSerializer.plainText().serialize(options.displayName())
            : shownName;
        if (name == null || name.isBlank()) {
            name = "Player";
        }
        return name.length() > 16 ? name.substring(0, 16) : name;
    }

    /** Team that hides the nameplate of one player model; the name stays within the 16 characters a team allows. */
    static String playerModelTeam(UUID subjectUuid) {
        return "fd_pm_" + subjectUuid.toString().replace("-", "").substring(0, 10);
    }

    /**
     * Packets a viewer needs before the player-model spawn: an unlisted player-info entry carrying the skin (the
     * client takes the skin of a spawned player from the entry with the same UUID) and, when the nameplate is
     * hidden, the team that hides it. The entry stays on the client until {@link #removePlayerModelFromClients}.
     */
    List<PacketWrapper<?>> playerModelPrelude(UUID subjectUuid) {
        PlayerModel model = subjectUuid == null ? null : registry.modelOf(subjectUuid);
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
    List<PacketWrapper<?>> playerModelPostlude(UUID subjectUuid, int entityId) {
        PlayerModel model = subjectUuid == null ? null : registry.modelOf(subjectUuid);
        if (model == null || model.options().effectiveSize() == 1.0) {
            return List.of();
        }
        return List.of(new WrapperPlayServerUpdateAttributes(
            entityId,
            List.of(new WrapperPlayServerUpdateAttributes.Property(Attributes.SCALE, model.options().effectiveSize(), List.of()))
        ));
    }

    void removePlayerModelFromClients(UUID subjectUuid, PlayerModel model) {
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
}
