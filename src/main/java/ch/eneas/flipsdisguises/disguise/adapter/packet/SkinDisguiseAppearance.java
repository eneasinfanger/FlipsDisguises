package ch.eneas.flipsdisguises.disguise.adapter.packet;

import ch.eneas.PluginMain;
import ch.eneas.flips.loader.api.Inject;
import ch.eneas.flips.loader.api.Injectable;
import ch.eneas.flipsdisguises.disguise.domain.PlayerDisguiseOptions;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.attribute.Attributes;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerUpdateAttributes;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerTeams;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Appearance options and name spoofing of a player wearing a skin disguise, applied to everyone but the player. */
@Injectable
public final class SkinDisguiseAppearance {

    private final PluginMain plugin;
    private final DisguiseRegistry registry;

    @Inject
    public SkinDisguiseAppearance(PluginMain plugin, DisguiseRegistry registry) {
        this.plugin = plugin;
        this.registry = registry;
    }

    public void setSpoofedPlayerName(UUID playerUuid, String spoofedName) {
        registry.setSpoofedName(playerUuid, spoofedName);
    }

    public void clearSpoofedPlayerName(UUID playerUuid) {
        registry.setSpoofedName(playerUuid, null);
    }

    public void applyPlayerAppearance(Player player, PlayerDisguiseOptions options) {
        UUID id = player.getUniqueId();
        clearPlayerAppearance(id);
        if (options == null) {
            return;
        }
        registry.putAppearance(id, player.getEntityId(), options);
        for (Player observer : player.getWorld().getPlayers()) {
            if (!observer.getUniqueId().equals(id)) {
                sendPlayerAppearance(player, observer);
            }
        }
    }

    public void clearPlayerAppearance(UUID playerUuid) {
        PlayerDisguiseOptions old = registry.removeAppearance(playerUuid);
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
    void rekeyPlayerAppearance(Player player) {
        UUID id = player.getUniqueId();
        if (!registry.hasAppearance(id)) {
            return;
        }
        registry.rebindAppearance(id, player.getEntityId());
    }

    static String appearanceTeam(UUID playerUuid) {
        return "fd_pa_" + playerUuid.toString().replace("-", "").substring(0, 10);
    }

    /**
     * Sends the appearance options to one observer: the nameplate team, then the metadata and scale that the spawn
     * bundle of a freshly tracked player cannot be patched for. Later server updates are patched in flight.
     */
    void sendPlayerAppearance(Player subject, Player observer) {
        UUID id = subject.getUniqueId();
        PlayerDisguiseOptions options = registry.appearanceOf(id);
        if (options == null || !subject.isValid() || !observer.isOnline()) {
            return;
        }
        var players = PacketEvents.getAPI().getPlayerManager();
        if (!options.isNametagVisible()) {
            String spoofed = registry.spoofedNameOf(id);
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

}
