package ch.eneas.flipsdisguises.disguise.adapter.packet;

import ch.eneas.flips.loader.api.Injectable;
import ch.eneas.flipsdisguises.disguise.domain.MobDisguiseOptions;
import ch.eneas.flipsdisguises.disguise.domain.PlayerDisguiseOptions;
import ch.eneas.flipsdisguises.disguise.domain.SkinSnapshot;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.player.Equipment;
import com.github.retrooper.packetevents.protocol.player.EquipmentSlot;
import org.bukkit.entity.EntityType;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The state of every active packet disguise, kept free of any packet or Bukkit-entity code so it can be tested on its
 * own. It is read from the netty threads (packet rewriting) and written from the main thread, so a disguise is one
 * immutable {@link DisguiseState} swapped in a single map operation: a reader sees either the old or the new
 * disguise, never a half-updated one. Equipment is likewise stored as immutable snapshots.
 */
@Injectable
public final class DisguiseRegistry {

    /** A skin shown on a non-player entity. The profile uses the entity's own UUID, which ties skin to entity. */
    public record PlayerModel(SkinSnapshot skin, String shownName, PlayerDisguiseOptions options, String profileName) {
    }

    /**
     * One entity's disguise. {@code type} is {@link EntityType#PLAYER} exactly when {@code model} is set (a player
     * model), and then {@code options} are the defaults.
     */
    public record DisguiseState(EntityType type, MobDisguiseOptions options, @Nullable PlayerModel model) {
    }

    /** The client-side-only decoy a disguised player sees in third person. */
    public record Decoy(int entityId, UUID uuid) {
    }

    private final Map<UUID, DisguiseState> states = new ConcurrentHashMap<>();
    /** Current entity id of each disguised entity; respawns and world changes give a player a new one. */
    private final Map<Integer, UUID> subjectByEntityId = new ConcurrentHashMap<>();
    private final Map<UUID, Decoy> decoys = new ConcurrentHashMap<>();
    /** Last-known equipment per slot: outgoing equipment packets are deltas that are merged into this. */
    private final Map<UUID, Map<EquipmentSlot, ItemStack>> equipment = new ConcurrentHashMap<>();

    /** Appearance options of real players wearing a skin disguise, and the entity id they currently have. */
    private final Map<UUID, PlayerDisguiseOptions> appearance = new ConcurrentHashMap<>();
    private final Map<Integer, UUID> appearanceSubjectByEntityId = new ConcurrentHashMap<>();
    /** Name spoofing for player-info packets of a skin disguise (tab list and overhead nameplate). */
    private final Map<UUID, String> spoofedNames = new ConcurrentHashMap<>();

    // --- disguise state ---

    public @Nullable DisguiseState stateOf(UUID subject) {
        return subject == null ? null : states.get(subject);
    }

    public @Nullable EntityType typeOf(UUID subject) {
        DisguiseState state = stateOf(subject);
        return state == null ? null : state.type();
    }

    public boolean isDisguised(UUID subject) {
        return stateOf(subject) != null;
    }

    public boolean isEmpty() {
        return states.isEmpty();
    }

    /** A live view of all disguises; iterate it, do not hold on to it. */
    public Map<UUID, DisguiseState> states() {
        return Collections.unmodifiableMap(states);
    }

    public MobDisguiseOptions optionsOf(UUID subject) {
        DisguiseState state = stateOf(subject);
        return state == null || state.options() == null ? MobDisguiseOptions.DEFAULT : state.options();
    }

    public @Nullable PlayerModel modelOf(UUID subject) {
        DisguiseState state = stateOf(subject);
        return state == null ? null : state.model();
    }

    /** Replaces the disguise of {@code subject}; returns the previous one, if any. */
    public @Nullable DisguiseState put(UUID subject, EntityType type, MobDisguiseOptions options, @Nullable PlayerModel model) {
        return states.put(subject, new DisguiseState(type, options == null ? MobDisguiseOptions.DEFAULT : options, model));
    }

    /** Forgets the disguise with its entity id and equipment; returns what was removed, if anything. */
    public @Nullable DisguiseState remove(UUID subject) {
        DisguiseState removed = states.remove(subject);
        equipment.remove(subject);
        subjectByEntityId.values().removeIf(subject::equals);
        return removed;
    }

    // --- entity ids ---

    /** Points the disguise of {@code subject} at its current entity id. No-op when it is not disguised. */
    public void bindEntityId(UUID subject, int entityId) {
        if (!states.containsKey(subject)) {
            return;
        }
        subjectByEntityId.values().removeIf(subject::equals);
        subjectByEntityId.put(entityId, subject);
    }

    public @Nullable UUID subjectOf(int entityId) {
        return subjectByEntityId.get(entityId);
    }

    /** The state of the disguised entity that currently has this id, or {@code null} if it is not disguised. */
    public @Nullable DisguiseState stateOfEntity(int entityId) {
        return stateOf(subjectByEntityId.get(entityId));
    }

    public boolean hasEntityId(int entityId) {
        return subjectByEntityId.containsKey(entityId);
    }

    /** The disguise type of the entity with this id; throws if it is not disguised (callers checked already). */
    public EntityType requireTypeOfEntity(int entityId) {
        DisguiseState state = stateOfEntity(entityId);
        if (state == null) {
            throw new IllegalStateException("No bukkit mob type for entity " + entityId);
        }
        return state.type();
    }

    public MobDisguiseOptions optionsOfEntity(int entityId) {
        DisguiseState state = stateOfEntity(entityId);
        return state == null || state.options() == null ? MobDisguiseOptions.DEFAULT : state.options();
    }

    // --- self decoys ---

    public @Nullable Decoy decoyOf(UUID subject) {
        return decoys.get(subject);
    }

    public @Nullable Integer decoyIdOf(UUID subject) {
        Decoy decoy = decoys.get(subject);
        return decoy == null ? null : decoy.entityId();
    }

    public boolean isDecoyId(int entityId) {
        return decoys.values().stream().anyMatch(d -> d.entityId() == entityId);
    }

    public void putDecoy(UUID subject, Decoy decoy) {
        decoys.put(subject, decoy);
    }

    public @Nullable Decoy removeDecoy(UUID subject) {
        return decoys.remove(subject);
    }

    // --- equipment ---

    /** The last-known equipment of {@code subject} as an immutable snapshot, or {@code null} if none is cached. */
    public @Nullable Map<EquipmentSlot, ItemStack> equipmentOf(UUID subject) {
        return equipment.get(subject);
    }

    public void setEquipment(UUID subject, Map<EquipmentSlot, ItemStack> slots) {
        equipment.put(subject, snapshot(slots));
    }

    /** Applies an equipment delta to the cached snapshot and returns the new snapshot. */
    public Map<EquipmentSlot, ItemStack> mergeEquipment(UUID subject, Iterable<Equipment> delta) {
        return equipment.compute(subject, (id, old) -> {
            EnumMap<EquipmentSlot, ItemStack> merged = new EnumMap<>(EquipmentSlot.class);
            if (old != null) {
                merged.putAll(old);
            }
            for (Equipment e : delta) {
                ItemStack item = e.getItem();
                merged.put(e.getSlot(), item == null ? ItemStack.EMPTY : item.copy());
            }
            return Collections.unmodifiableMap(merged);
        });
    }

    private static Map<EquipmentSlot, ItemStack> snapshot(Map<EquipmentSlot, ItemStack> slots) {
        EnumMap<EquipmentSlot, ItemStack> copy = new EnumMap<>(EquipmentSlot.class);
        copy.putAll(slots);
        return Collections.unmodifiableMap(copy);
    }

    // --- skin-disguise appearance and name spoofing ---

    public @Nullable PlayerDisguiseOptions appearanceOf(UUID player) {
        return appearance.get(player);
    }

    public boolean hasAppearance(UUID player) {
        return appearance.containsKey(player);
    }

    /** The skinned player who currently has this entity id, or {@code null}. */
    public @Nullable UUID appearanceSubjectOf(int entityId) {
        return appearanceSubjectByEntityId.get(entityId);
    }

    public void putAppearance(UUID player, int entityId, PlayerDisguiseOptions options) {
        appearance.put(player, options);
        appearanceSubjectByEntityId.put(entityId, player);
    }

    public @Nullable PlayerDisguiseOptions removeAppearance(UUID player) {
        appearanceSubjectByEntityId.values().removeIf(player::equals);
        return appearance.remove(player);
    }

    /** Re-keys the appearance of a player whose entity id changed. No-op without an appearance. */
    public void rebindAppearance(UUID player, int entityId) {
        if (!appearance.containsKey(player)) {
            return;
        }
        appearanceSubjectByEntityId.values().removeIf(player::equals);
        appearanceSubjectByEntityId.put(entityId, player);
    }

    public @Nullable String spoofedNameOf(UUID player) {
        return spoofedNames.get(player);
    }

    public void setSpoofedName(UUID player, @Nullable String name) {
        if (name == null || name.isBlank()) {
            spoofedNames.remove(player);
        } else {
            spoofedNames.put(player, name);
        }
    }
}
