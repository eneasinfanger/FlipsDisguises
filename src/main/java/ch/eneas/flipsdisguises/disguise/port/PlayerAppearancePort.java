package ch.eneas.flipsdisguises.disguise.port;

import ch.eneas.flipsdisguises.disguise.domain.PlayerLookBackup;
import ch.eneas.flipsdisguises.disguise.domain.SkinSnapshot;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

public interface PlayerAppearancePort {

    PlayerLookBackup capture(Player player);

    void applyImpersonation(Player player, SkinSnapshot skin, String shownNamePlain);

    /** Labels the player as the mob; a {@code null} displayName falls back to the mob type's readable name. */
    void applyMobLabels(Player player, EntityType type, @Nullable Component displayName);

    void restore(Player player, PlayerLookBackup backup, boolean resendViewers);
}
