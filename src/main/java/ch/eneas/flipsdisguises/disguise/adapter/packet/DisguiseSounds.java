package ch.eneas.flipsdisguises.disguise.adapter.packet;

import ch.eneas.PluginMain;
import ch.eneas.flips.loader.api.Inject;
import ch.eneas.flips.loader.api.Injectable;
import com.github.retrooper.packetevents.util.Vector3i;
import com.github.retrooper.packetevents.protocol.sound.Sound;
import com.github.retrooper.packetevents.protocol.sound.StaticSound;
import com.github.retrooper.packetevents.resources.ResourceLocation;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Replaces the sounds of a disguised entity with its disguise mob's. Entity-bound sounds are remapped directly;
 * positional ones carry no entity id, so they are matched against a per-tick snapshot of disguised positions.
 */
@Injectable
public final class DisguiseSounds {

    private final PluginMain plugin;
    private final DisguiseRegistry registry;
    private volatile BukkitTask anchorTask;

    /** Radius (blocks) within which a positional sound is attributed to a disguised entity. */
    private static final double POSITIONAL_SOUND_RADIUS_SQ = 1.5 * 1.5;
    /**
     * Per-tick snapshot of disguised entity positions. Positional {@code SOUND_EFFECT} packets carry no entity id and
     * are written off the main thread, so they are matched against this snapshot instead of live Bukkit entities.
     */
    private volatile Map<UUID, SoundAnchor> soundAnchors = Map.of();
    private final Map<String, Boolean> soundExistsCache = new ConcurrentHashMap<>();
    /** @param realPrefix sound id prefix of the real entity, e.g. {@code entity.player} */
    private record SoundAnchor(double x, double y, double z, String realPrefix, EntityType disguise) {
    }

    @Inject
    public DisguiseSounds(PluginMain plugin, DisguiseRegistry registry) {
        this.plugin = plugin;
        this.registry = registry;
    }

    public void start() {
        if (anchorTask == null) {
            anchorTask = plugin.getServer().getScheduler().runTaskTimer(plugin, this::snapshotSoundAnchors, 1L, 1L);
        }
    }

    public void stop() {
        if (anchorTask != null) {
            anchorTask.cancel();
            anchorTask = null;
        }
        soundAnchors = Map.of();
    }

    /**
     * Called before the hurt/death sound is sent, so the anchor is exact even when the entity is moving fast
     * (falls, knockback) and the per-tick snapshot would be several blocks off.
     */
    void refreshAnchor(Entity entity) {
        EntityType disguise = registry.typeOf(entity.getUniqueId());
        if (disguise == null) {
            return;
        }
        Map<UUID, SoundAnchor> next = new HashMap<>(soundAnchors);
        next.put(entity.getUniqueId(), DisguiseSounds.soundAnchorOf(entity, disguise));
        soundAnchors = next;
    }

    static SoundAnchor soundAnchorOf(Entity entity, EntityType disguise) {
        String prefix = entity instanceof Player ? "entity.player" : "entity." + entity.getType().getKey().getKey();
        return new SoundAnchor(entity.getX(), entity.getY(), entity.getZ(), prefix, disguise);
    }

    /**
     * Replaces entity-bound sounds (ambient, hurt, death) of a disguised entity with the disguise mob's
     * counterpart: {@code entity.<type>.<suffix>} where suffix is ambient/hurt/death based on the original sound.
     * Sounds from the real subject's sounds (e.g. player hurt) are played as the mob's.
     */
    Sound mapDisguiseSound(Sound original, EntityType bukkitMob) {
        return mapDisguiseSound(original, bukkitMob, null);
    }

    /**
     * @param requiredPrefix when non-null, only sounds under this prefix (the real entity's own sounds) are remapped
     */
    Sound mapDisguiseSound(Sound original, EntityType bukkitMob, String requiredPrefix) {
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

    boolean soundExists(String key) {
        return soundExistsCache.computeIfAbsent(
            key,
            k -> Registry.SOUNDS.get(NamespacedKey.minecraft(k)) != null
        );
    }

    /**
     * Positional sounds (the vanilla path for entity hurt/death/ambient) carry no entity id, so the nearest disguised
     * entity whose real type produced the sound is looked up by position.
     */
    Sound mapPositionalDisguiseSound(Sound original, Vector3i eighths) {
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

    void snapshotSoundAnchors() {
        if (registry.isEmpty()) {
            if (!soundAnchors.isEmpty()) {
                soundAnchors = Map.of();
            }
            return;
        }
        Map<UUID, SoundAnchor> previous = soundAnchors;
        Map<UUID, SoundAnchor> next = new HashMap<>();
        for (Map.Entry<UUID, DisguiseRegistry.DisguiseState> e : registry.states().entrySet()) {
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
            next.put(e.getKey(), DisguiseSounds.soundAnchorOf(entity, e.getValue().type()));
        }
        soundAnchors = next;
    }

}
