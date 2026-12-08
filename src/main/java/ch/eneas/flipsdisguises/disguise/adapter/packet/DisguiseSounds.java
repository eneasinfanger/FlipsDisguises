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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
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
        next.put(entity.getUniqueId(), soundAnchorOf(entity, disguise));
        soundAnchors = next;
    }

    static SoundAnchor soundAnchorOf(Entity entity, EntityType disguise) {
        String prefix = entity instanceof Player ? "entity.player" : "entity." + entity.getType().getKey().getKey();
        return new SoundAnchor(entity.getX(), entity.getY(), entity.getZ(), prefix, disguise);
    }

    /**
     * Replaces the entity sounds of a disguised entity with the disguise mob's counterpart: the same
     * {@code entity.<mob>.<rest>} if it exists, else a role fallback (see {@link #fallbacksFor}).
     * Sounds from the real subject (e.g. player hurt) are played as the mob's.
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
        // Sound variants use a suffixed id (entity.cow_moody.hurt), so accept entity.<type>_<variant>. too
        if (requiredPrefix != null && !name.startsWith(requiredPrefix + ".")
            && !(name.startsWith(requiredPrefix + "_") && name.indexOf('.', requiredPrefix.length()) > 0)) {
            return null;
        }
        // entity.<type>.<rest>; <rest> may itself contain dots (entity.player.attack.strong)
        int restStart = name.indexOf('.', "entity.".length());
        if (restStart < 0) {
            return null;
        }
        String type = name.substring("entity.".length(), restStart);
        String rest = name.substring(restStart + 1);
        String mobPrefix = "entity." + bukkitMob.getKey().getKey() + ".";
        List<String> candidates = new ArrayList<>();
        // 1. The same sound on the disguise mob
        if (!type.equals("generic")) {
            candidates.add(rest);
        }
        // 2. The role the sound plays, for mobs that lack the exact one
        candidates.addAll(fallbacksFor(rest));
        for (String candidate : candidates) {
            String mappedKey = mobPrefix + candidate;
            if (mappedKey.equals(name)) {
                return null;
            }
            if (soundExists(mappedKey)) {
                return new StaticSound(new ResourceLocation("minecraft", mappedKey), null);
            }
        }
        return null;
    }

    /** Role based fallbacks, tried in order; sounds with no recognised role are only mapped by exact match. */
    static List<String> fallbacksFor(String rest) {
        if (rest.startsWith("hurt")) {
            return List.of("hurt");
        }
        if (rest.equals("death")) {
            return List.of("death");
        }
        if (rest.equals("ambient") || rest.equals("say") || rest.equals("idle")) {
            return List.of("ambient");
        }
        if (rest.startsWith("attack")) {
            return List.of("attack", "hurt", "ambient");
        }
        return List.of();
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
            next.put(e.getKey(), soundAnchorOf(entity, e.getValue().type()));
        }
        soundAnchors = next;
    }

}
